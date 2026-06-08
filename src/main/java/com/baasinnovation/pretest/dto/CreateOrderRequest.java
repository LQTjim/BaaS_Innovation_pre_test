package com.baasinnovation.pretest.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Create order request")
public record CreateOrderRequest(
		@NotEmpty
		@Size(max = 20)
		List<@NotNull @Valid CreateOrderItemRequest> items) {
}
