package com.baasinnovation.pretest.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

import com.baasinnovation.pretest.entity.CustomerOrder;

@Schema(description = "Order response")
public record OrderResponse(
		@Schema(example = "1") Long id,
		@Schema(example = "CREATED") String status,
		@Schema(example = "2970.00") BigDecimal totalAmount,
		List<OrderItemResponse> items,
		Instant createdAt) {

	public static OrderResponse from(CustomerOrder order) {
		return new OrderResponse(
				order.getId(),
				order.getStatus().name(),
				order.getTotalAmount(),
				order.getItems().stream()
						.map(OrderItemResponse::from)
						.toList(),
				order.getCreatedAt());
	}

}
