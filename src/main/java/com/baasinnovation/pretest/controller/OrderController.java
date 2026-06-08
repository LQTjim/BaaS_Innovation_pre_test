package com.baasinnovation.pretest.controller;

import com.baasinnovation.pretest.dto.CreateOrderRequest;
import com.baasinnovation.pretest.dto.OrderResponse;
import com.baasinnovation.pretest.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Orders", description = "用戶下單")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/orders")
public class OrderController {

	private final OrderService orderService;

	public OrderController(OrderService orderService) {
		this.orderService = orderService;
	}

	@Operation(summary = "建立訂單")
	@PreAuthorize("hasRole('USER')")
	@PostMapping
	public ResponseEntity<OrderResponse> createOrder(Authentication authentication,
			@Valid @RequestBody CreateOrderRequest request) {
		OrderResponse response = orderService.createOrder(authentication.getName(), request);
		return ResponseEntity
				.status(HttpStatus.CREATED)
				.body(response);
	}

}
