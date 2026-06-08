package com.baasinnovation.pretest.dto;

import com.baasinnovation.pretest.validation.NotZero;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Adjust product stock request. Positive delta increases stock, negative delta decreases stock.")
public record AdjustProductStockRequest(
		@NotNull
		@Min(value = -1_000_000)
		@Max(value = 1_000_000)
		@NotZero
		@Schema(example = "-3") Integer delta) {
}
