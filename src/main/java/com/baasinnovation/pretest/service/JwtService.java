package com.baasinnovation.pretest.service;

import java.time.Instant;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import com.baasinnovation.pretest.entity.AppUser;

@Service
public class JwtService {

	private final JwtEncoder jwtEncoder;
	private final long expiresInSeconds;

	public JwtService(JwtEncoder jwtEncoder,
			@Value("${app.jwt.expires-in-seconds}") long expiresInSeconds) {
		this.jwtEncoder = jwtEncoder;
		this.expiresInSeconds = expiresInSeconds;
	}

	public String generateToken(AppUser user) {
		Instant now = Instant.now();
		JwtClaimsSet claims = JwtClaimsSet.builder()
				.subject(user.getUsername())
				.issuedAt(now)
				.expiresAt(now.plusSeconds(expiresInSeconds))
				.claim("role", user.getRole().getCode().name())
				.build();

		JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
		return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
	}

	public long getExpiresInSeconds() {
		return expiresInSeconds;
	}

}
