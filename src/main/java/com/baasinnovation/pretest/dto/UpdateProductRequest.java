package com.baasinnovation.pretest.dto;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Schema(description = "Update product basic information request. Stock quantity is adjusted by the stock endpoint.")
public record UpdateProductRequest(
		@Size(max = 150)
		@Pattern(regexp = ".*\\S.*")
		@Schema(example = "藍牙耳機") String name,
		@Schema(example = "入門款無線藍牙耳機") String description,
		@Positive
		@Schema(example = "1290.00") BigDecimal price) {
}
