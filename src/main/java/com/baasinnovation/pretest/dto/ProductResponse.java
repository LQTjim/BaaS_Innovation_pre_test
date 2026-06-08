package com.baasinnovation.pretest.dto;

import java.math.BigDecimal;
import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

import com.baasinnovation.pretest.entity.Product;

@Schema(description = "Product response")
public record ProductResponse(
		@Schema(example = "1") Long id,
		@Schema(example = "藍牙耳機") String name,
		@Schema(example = "入門款無線藍牙耳機") String description,
		@Schema(example = "1290.00") BigDecimal price,
		@Schema(example = "50") int stockQuantity,
		Instant createdAt,
		Instant updatedAt) {

	public static ProductResponse from(Product product) {
		return new ProductResponse(
				product.getId(),
				product.getName(),
				product.getDescription(),
				product.getPrice(),
				product.getStockQuantity(),
				product.getCreatedAt(),
				product.getUpdatedAt());
	}

}
