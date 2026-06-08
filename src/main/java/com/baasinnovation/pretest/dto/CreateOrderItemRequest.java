package com.baasinnovation.pretest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Create order item request")
public record CreateOrderItemRequest(
		@NotNull
		@Schema(example = "1") Long productId,
		@NotNull
		@Min(1)
		@Max(1000)
		@Schema(example = "2") Integer quantity) {
}
