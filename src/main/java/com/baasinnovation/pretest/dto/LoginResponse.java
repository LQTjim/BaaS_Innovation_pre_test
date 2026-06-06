package com.baasinnovation.pretest.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Login response")
public record LoginResponse(
		@Schema(description = "JWT access token. Use it as: Authorization: Bearer <accessToken>") String accessToken,
		@Schema(example = "86400") long expiresIn,
		@Schema(example = "admin") String username,
		@Schema(example = "ADMIN") String role) {
}
