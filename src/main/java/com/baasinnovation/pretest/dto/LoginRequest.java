package com.baasinnovation.pretest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Login request")
public record LoginRequest(
		@NotBlank
		@Schema(example = "admin") String username,
		@NotBlank
		@Schema(example = "test1234") String password) {
}
