package com.baasinnovation.pretest.dto;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;

import com.baasinnovation.pretest.entity.OrderItem;

@Schema(description = "Order item response")
public record OrderItemResponse(
		@Schema(example = "1") Long productId,
		@Schema(example = "藍牙耳機 001") String productName,
		@Schema(example = "1290.00") BigDecimal unitPrice,
		@Schema(example = "2") int quantity,
		@Schema(example = "2580.00") BigDecimal subtotal) {

	public static OrderItemResponse from(OrderItem item) {
		return new OrderItemResponse(
				item.getProduct().getId(),
				item.getProductName(),
				item.getUnitPrice(),
				item.getQuantity(),
				item.getSubtotal());
	}

}
