package com.baasinnovation.pretest.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Product list response")
public record ProductListResponse(
		List<ProductResponse> items,
		@Schema(example = "1") int page,
		@Schema(example = "20") int size,
		@Schema(example = "1") int totalPages) {
}
