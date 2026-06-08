package com.baasinnovation.pretest.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultMatcher;

import com.baasinnovation.pretest.dto.LoginRequest;

public class AuthTestClient {

	private static final String DEFAULT_PASSWORD = "test1234";

	private final MockMvc mockMvc;

	private final ObjectMapper objectMapper;

	public AuthTestClient(MockMvc mockMvc, ObjectMapper objectMapper) {
		this.mockMvc = mockMvc;
		this.objectMapper = objectMapper;
	}

	public String adminToken() throws Exception {
		return tokenFor("admin");
	}

	public String userToken() throws Exception {
		return tokenFor("user");
	}

	public String tokenFor(String username) throws Exception {
		return login(username, DEFAULT_PASSWORD).andReturnToken();
	}

	public LoginResult login(String username, String password) throws Exception {
		MvcResult result = mockMvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(new LoginRequest(username, password))))
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.accessToken").isNotEmpty())
				.andReturn();

		return new LoginResult(result, objectMapper);
	}

	public static class LoginResult {

		private final MvcResult result;

		private final ObjectMapper objectMapper;

		LoginResult(MvcResult result, ObjectMapper objectMapper) {
			this.result = result;
			this.objectMapper = objectMapper;
		}

		public LoginResult andExpect(ResultMatcher matcher) throws Exception {
			matcher.match(result);
			return this;
		}

		public String andReturnToken() throws Exception {
			JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
			return response.get("accessToken").asText();
		}

	}

}
