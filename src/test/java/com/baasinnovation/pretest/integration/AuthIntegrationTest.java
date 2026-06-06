package com.baasinnovation.pretest.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.baasinnovation.pretest.dto.LoginRequest;
import com.baasinnovation.pretest.support.PostgresIntegrationTest;

@SpringBootTest
@AutoConfigureMockMvc
class AuthIntegrationTest extends PostgresIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JwtEncoder jwtEncoder;

	@Test
	void shouldRunFlywayAndSeedUsersWithHashedPasswords() {
		List<String> roles = jdbcTemplate.queryForList("SELECT code FROM roles ORDER BY code", String.class);
		assertThat(roles).containsExactly("ADMIN", "USER");

		String adminPasswordHash = jdbcTemplate.queryForObject(
				"SELECT password_hash FROM app_users WHERE username = 'admin'",
				String.class);

		assertThat(adminPasswordHash)
				.isNotEqualTo("test1234")
				.startsWith("$2");
	}

	@Test
	void adminCanLoginAndReceiveJwt() throws Exception {
		String token = loginAndReturnToken("admin", "test1234")
				.andExpect(jsonPath("$.expiresIn").value(86400))
				.andExpect(jsonPath("$.username").value("admin"))
				.andExpect(jsonPath("$.role").value("ADMIN"))
				.andReturnToken();

		Jwt jwt = jwtDecoder.decode(token);
		assertThat(jwt.getSubject()).isEqualTo("admin");
		assertThat(jwt.getClaimAsString("role")).isEqualTo("ADMIN");
		assertThat(jwt.getIssuedAt()).isNotNull();
		assertThat(jwt.getExpiresAt()).isNotNull();
	}

	@Test
	void userCanLoginAndReceiveJwt() throws Exception {
		loginAndReturnToken("user", "test1234")
				.andExpect(jsonPath("$.username").value("user"))
				.andExpect(jsonPath("$.role").value("USER"));
	}

	@Test
	void wrongPasswordShouldReturnGeneralUnauthorizedError() throws Exception {
		mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"username":"admin","password":"wrong-password"}
						"""))
				.andExpect(status().isUnauthorized())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.code").value("AUTH_INVALID_CREDENTIALS"))
				.andExpect(jsonPath("$.message").value("帳號或密碼不正確"));
	}

	@Test
	void unknownUsernameShouldReturnSameGeneralUnauthorizedError() throws Exception {
		mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"username":"nobody","password":"test1234"}
						"""))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("AUTH_INVALID_CREDENTIALS"))
				.andExpect(jsonPath("$.message").value("帳號或密碼不正確"));
	}

	@Test
	void publicEndpointsShouldNotRequireToken() throws Exception {
		mockMvc.perform(get("/api/health"))
				.andExpect(status().isOk());

		mockMvc.perform(get("/v3/api-docs"))
				.andExpect(status().isOk());
	}

	@Test
	void protectedEndpointWithoutTokenShouldReturnJsonUnauthorizedError() throws Exception {
		mockMvc.perform(get("/api/protected-resource"))
				.andExpect(status().isUnauthorized())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.code").value("AUTH_UNAUTHORIZED"))
				.andExpect(jsonPath("$.message").value("未授權或 token 無效"));
	}

	@Test
	void protectedEndpointWithExpiredTokenShouldReturnJsonUnauthorizedError() throws Exception {
		String token = generateToken("admin", "ADMIN", Instant.now().minusSeconds(3_600),
				Instant.now().minusSeconds(60));

		mockMvc.perform(get("/api/protected-resource")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isUnauthorized())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.code").value("AUTH_UNAUTHORIZED"))
				.andExpect(jsonPath("$.message").value("未授權或 token 無效"));
	}

	@Test
	void protectedEndpointWithMalformedTokenShouldReturnJsonUnauthorizedError() throws Exception {
		mockMvc.perform(get("/api/protected-resource")
				.header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt"))
				.andExpect(status().isUnauthorized())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.code").value("AUTH_UNAUTHORIZED"))
				.andExpect(jsonPath("$.message").value("未授權或 token 無效"));
	}

	@Test
	void protectedEndpointWithInvalidSignatureTokenShouldReturnJsonUnauthorizedError() throws Exception {
		SecretKey wrongSecretKey = new SecretKeySpec(
				"wrong-secret-for-jwt-signature-test".getBytes(StandardCharsets.UTF_8),
				"HmacSHA256");
		JwtEncoder wrongJwtEncoder = new NimbusJwtEncoder(new ImmutableSecret<>(wrongSecretKey));
		String token = generateToken(wrongJwtEncoder, "admin", "ADMIN", Instant.now(),
				Instant.now().plusSeconds(3_600));

		mockMvc.perform(get("/api/protected-resource")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isUnauthorized())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.code").value("AUTH_UNAUTHORIZED"))
				.andExpect(jsonPath("$.message").value("未授權或 token 無效"));
	}

	@Test
	void validTokenShouldPassSecurityFilter() throws Exception {
		String token = loginAndReturnToken("admin", "test1234").andReturnToken();

		mockMvc.perform(get("/api/protected-resource")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isNotFound());
	}

	private LoginResult loginAndReturnToken(String username, String password) throws Exception {
		MvcResult result = mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(new LoginRequest(username, password))))
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.accessToken").isNotEmpty())
				.andReturn();

		return new LoginResult(result);
	}

	private String generateToken(String username, String role, Instant issuedAt, Instant expiresAt) {
		return generateToken(jwtEncoder, username, role, issuedAt, expiresAt);
	}

	private String generateToken(JwtEncoder tokenEncoder, String username, String role,
			Instant issuedAt, Instant expiresAt) {
		JwtClaimsSet claims = JwtClaimsSet.builder()
				.subject(username)
				.issuedAt(issuedAt)
				.expiresAt(expiresAt)
				.claim("role", role)
				.build();

		return tokenEncoder.encode(JwtEncoderParameters.from(
				JwsHeader.with(MacAlgorithm.HS256).build(),
				claims)).getTokenValue();
	}

	private class LoginResult {

		private final MvcResult result;

		LoginResult(MvcResult result) {
			this.result = result;
		}

		LoginResult andExpect(org.springframework.test.web.servlet.ResultMatcher matcher) throws Exception {
			matcher.match(result);
			return this;
		}

		String andReturnToken() throws Exception {
			JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
			return response.get("accessToken").asText();
		}

	}

}
