package com.baasinnovation.pretest.dto;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

@Schema(description = "Create product request")
public record CreateProductRequest(
		@NotBlank
		@Size(max = 150)
		@Schema(example = "藍牙耳機") String name,
		@Schema(example = "入門款無線藍牙耳機") String description,
		@NotNull
		@Positive
		@Schema(example = "1290.00") BigDecimal price,
		@NotNull
		@PositiveOrZero
		@Schema(example = "50") Integer stockQuantity) {
}
