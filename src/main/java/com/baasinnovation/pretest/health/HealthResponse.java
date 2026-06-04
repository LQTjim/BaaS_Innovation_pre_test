package com.baasinnovation.pretest.health;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Health check result")
public record HealthResponse(
		@Schema(example = "ok") String status) {
}
