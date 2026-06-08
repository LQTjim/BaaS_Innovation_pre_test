package com.baasinnovation.pretest.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baasinnovation.pretest.dto.CreateOrderItemRequest;
import com.baasinnovation.pretest.dto.CreateOrderRequest;
import com.baasinnovation.pretest.dto.OrderResponse;
import com.baasinnovation.pretest.entity.AppUser;
import com.baasinnovation.pretest.entity.CustomerOrder;
import com.baasinnovation.pretest.entity.OrderItem;
import com.baasinnovation.pretest.entity.Product;
import com.baasinnovation.pretest.exception.InsufficientStockException;
import com.baasinnovation.pretest.exception.InvalidCredentialsException;
import com.baasinnovation.pretest.exception.InvalidRequestException;
import com.baasinnovation.pretest.exception.ProductNotFoundException;
import com.baasinnovation.pretest.repository.AppUserRepository;
import com.baasinnovation.pretest.repository.OrderRepository;
import com.baasinnovation.pretest.repository.ProductRepository;
import com.baasinnovation.pretest.repository.ProductStockJdbcRepository;

@Service
public class OrderService {

	private final AppUserRepository appUserRepository;

	private final ProductRepository productRepository;

	private final ProductStockJdbcRepository productStockJdbcRepository;

	private final OrderRepository orderRepository;

	public OrderService(AppUserRepository appUserRepository,
			ProductRepository productRepository,
			ProductStockJdbcRepository productStockJdbcRepository,
			OrderRepository orderRepository) {
		this.appUserRepository = appUserRepository;
		this.productRepository = productRepository;
		this.productStockJdbcRepository = productStockJdbcRepository;
		this.orderRepository = orderRepository;
	}

	@Transactional
	public OrderResponse createOrder(String username, CreateOrderRequest request) {
		AppUser user = appUserRepository.findByUsernameAndEnabledTrue(username)
				.orElseThrow(InvalidCredentialsException::new);
		Map<Long, Integer> quantitiesByProductId = buildSortedQuantities(request.items());
		List<Product> lockedProducts = productRepository.findActiveByIdInForUpdate(quantitiesByProductId.keySet());

		if (lockedProducts.size() != quantitiesByProductId.size()) {
			throw new ProductNotFoundException();
		}

		// 將 locked products 轉成 productId -> Product 的查找表
		Map<Long, Product> productsById = lockedProducts.stream()
				.collect(Collectors.toMap(Product::getId, Function.identity()));

		BigDecimal totalAmount = BigDecimal.ZERO;
		List<OrderItem> orderItems = new ArrayList<>();

		for (Map.Entry<Long, Integer> entry : quantitiesByProductId.entrySet()) {
			Product product = productsById.get(entry.getKey());
			int quantity = entry.getValue();
			if (product.getStockQuantity() < quantity) {
				throw new InsufficientStockException();
			}

			BigDecimal unitPrice = product.getPrice();
			BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(quantity));
			totalAmount = totalAmount.add(subtotal);
			orderItems.add(new OrderItem(product, product.getName(), unitPrice, quantity, subtotal));
		}

		int updatedRows = productStockJdbcRepository.decrementStockQuantities(quantitiesByProductId);
		if (updatedRows != quantitiesByProductId.size()) {
			throw new InsufficientStockException();
		}

		CustomerOrder order = new CustomerOrder(user, totalAmount);
		orderItems.forEach(order::addItem);
		return OrderResponse.from(orderRepository.saveAndFlush(order));
	}

	private Map<Long, Integer> buildSortedQuantities(List<CreateOrderItemRequest> items) {
		Set<Long> uniqueProductIds = items.stream()
				.map(CreateOrderItemRequest::productId)
				.collect(Collectors.toSet());
		if (uniqueProductIds.size() != items.size()) {
			throw new InvalidRequestException();
		}

		Map<Long, Integer> quantitiesByProductId = new LinkedHashMap<>();
		items.stream()
				.sorted(Comparator.comparing(CreateOrderItemRequest::productId))
				.forEach(item -> quantitiesByProductId.put(item.productId(), item.quantity()));

		return quantitiesByProductId;
	}

}
