package com.baasinnovation.pretest.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "API error response")
public record ApiErrorResponse(
		@Schema(example = "AUTH_INVALID_CREDENTIALS") String code,
		@Schema(example = "帳號或密碼不正確") String message) {
}
