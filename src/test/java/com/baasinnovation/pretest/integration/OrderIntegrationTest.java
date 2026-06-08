package com.baasinnovation.pretest.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.baasinnovation.pretest.support.AuthTestClient;
import com.baasinnovation.pretest.support.PostgresIntegrationTest;
import com.baasinnovation.pretest.support.ProductTestClient;

@SpringBootTest
@AutoConfigureMockMvc
class OrderIntegrationTest extends PostgresIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	private AuthTestClient authTestClient;

	private ProductTestClient productTestClient;

	private String adminToken;

	private String userToken;

	@BeforeEach
	void setUp() throws Exception {
		authTestClient = new AuthTestClient(mockMvc, objectMapper);
		productTestClient = new ProductTestClient(mockMvc, objectMapper);
		adminToken = authTestClient.adminToken();
		userToken = authTestClient.userToken();
	}

	@AfterEach
	void cleanOrders() {
		jdbcTemplate.update("DELETE FROM order_items");
		jdbcTemplate.update("DELETE FROM orders");
	}

	@Test
	void userCanCreateMultiProductOrderAndStockShouldDecrease() throws Exception {
		Long firstProductId = productTestClient.createAndReturnId(adminToken, "訂單商品 A", "100.00", 5);
		Long secondProductId = productTestClient.createAndReturnId(adminToken, "訂單商品 B", "200.00", 3);

		MvcResult result = mockMvc.perform(post("/api/orders")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "items": [
						    {"productId": %d, "quantity": 2},
						    {"productId": %d, "quantity": 1}
						  ]
						}
				""".formatted(firstProductId, secondProductId)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.status").value("CREATED"))
				.andExpect(jsonPath("$.totalAmount").value(400.0))
				.andExpect(jsonPath("$.items.length()").value(2))
				.andExpect(jsonPath("$.items[0].productId").value(firstProductId.intValue()))
				.andExpect(jsonPath("$.items[0].productName").value("訂單商品 A"))
				.andExpect(jsonPath("$.items[0].unitPrice").value(100.0))
				.andExpect(jsonPath("$.items[0].quantity").value(2))
				.andExpect(jsonPath("$.items[0].subtotal").value(200.0))
				.andExpect(jsonPath("$.items[1].productId").value(secondProductId.intValue()))
				.andExpect(jsonPath("$.items[1].subtotal").value(200.0))
				.andReturn();

		Long orderId = objectMapper.readTree(result.getResponse().getContentAsString())
				.get("id")
				.asLong();

		assertThat(stockQuantityOf(firstProductId)).isEqualTo(3);
		assertThat(stockQuantityOf(secondProductId)).isEqualTo(2);
		assertThat(orderItemCount(orderId)).isEqualTo(2);
	}


	@Test
	void createOrderWithoutTokenShouldReturnUnauthorized() throws Exception {
		mockMvc.perform(post("/api/orders")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"items":[{"productId":1,"quantity":1}]}
						"""))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("AUTH_UNAUTHORIZED"));
	}

	@Test
	void createOrderWithInvalidRequestShouldReturnValidationError() throws Exception {
		mockMvc.perform(post("/api/orders")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"items":[]}
						"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

		mockMvc.perform(post("/api/orders")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"items":[{"productId":1,"quantity":0}]}
						"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

		mockMvc.perform(post("/api/orders")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"items":[{"productId":1,"quantity":1001}]}
						"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
	}

	@Test
	void createOrderWithDuplicateProductIdShouldReturnValidationError() throws Exception {
		Long productId = productTestClient.createAndReturnId(adminToken, "重複商品", "100.00", 5);

		mockMvc.perform(post("/api/orders")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "items": [
						    {"productId": %d, "quantity": 1},
						    {"productId": %d, "quantity": 1}
						  ]
						}
						""".formatted(productId, productId)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
	}

	@Test
	void createOrderWithUnknownProductShouldReturnNotFound() throws Exception {
		mockMvc.perform(post("/api/orders")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"items":[{"productId":-1,"quantity":1}]}
						"""))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("PRODUCT_NOT_FOUND"));
	}

	@Test
	void createOrderWithSoftDeletedProductShouldReturnNotFound() throws Exception {
		Long productId = productTestClient.createAndReturnId(adminToken, "已刪除下單商品", "100.00", 5);

		mockMvc.perform(delete("/api/admin/products/{id}", productId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isNoContent());

		mockMvc.perform(post("/api/orders")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"items":[{"productId":%d,"quantity":1}]}
						""".formatted(productId)))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("PRODUCT_NOT_FOUND"));
	}

	@Test
	void createOrderWithInsufficientStockShouldRollbackAllStockUpdates() throws Exception {
		Long lowStockProductId = productTestClient.createAndReturnId(adminToken, "庫存不足下單商品", "100.00", 1);
		Long enoughStockProductId = productTestClient.createAndReturnId(adminToken, "庫存足夠下單商品", "200.00", 5);
		Integer orderCountBefore = orderCount();

		mockMvc.perform(post("/api/orders")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "items": [
						    {"productId": %d, "quantity": 2},
						    {"productId": %d, "quantity": 1}
						  ]
						}
						""".formatted(lowStockProductId, enoughStockProductId)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"))
				.andExpect(jsonPath("$.message").value("庫存不足"));

		assertThat(stockQuantityOf(lowStockProductId)).isEqualTo(1);
		assertThat(stockQuantityOf(enoughStockProductId)).isEqualTo(5);
		assertThat(orderCount()).isEqualTo(orderCountBefore);
	}

	@Test
	void concurrentOrdersShouldNotMakeStockNegative() throws Exception {
		Long productId = productTestClient.createAndReturnId(adminToken, "併發下單商品", "100.00", 5);
		Integer orderCountBefore = orderCount();
		ExecutorService executorService = Executors.newFixedThreadPool(10);
		CountDownLatch ready = new CountDownLatch(10);
		CountDownLatch start = new CountDownLatch(1);
		List<Future<Integer>> futures = new ArrayList<>();

		try {
			IntStream.range(0, 10)
					.forEach(index -> futures.add(executorService.submit(() -> {
						ready.countDown();
						start.await();
						MvcResult result = mockMvc.perform(post("/api/orders")
								.header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken)
								.contentType(MediaType.APPLICATION_JSON)
								.content("""
										{"items":[{"productId":%d,"quantity":1}]}
										""".formatted(productId)))
								.andReturn();
						return result.getResponse().getStatus();
					})));

			assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
			start.countDown();

			List<Integer> statuses = new ArrayList<>();
			for (Future<Integer> future : futures) {
				statuses.add(future.get(10, TimeUnit.SECONDS));
			}

			assertThat(statuses).allSatisfy(status ->
					assertThat(status).isIn(201, 409));
			assertThat(statuses).filteredOn(status -> status == 201).hasSize(5);
			assertThat(statuses).filteredOn(status -> status == 409).hasSize(5);
			assertThat(orderCount()).isEqualTo(orderCountBefore + 5);
			assertThat(stockQuantityOf(productId)).isZero();
		}
		finally {
			executorService.shutdownNow();
		}
	}

	private Integer stockQuantityOf(Long productId) {
		return jdbcTemplate.queryForObject(
				"SELECT stock_quantity FROM products WHERE id = ?",
				Integer.class,
				productId);
	}

	private Integer orderItemCount(Long orderId) {
		return jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM order_items WHERE order_id = ?",
				Integer.class,
				orderId);
	}

	private Integer orderCount() {
		return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM orders", Integer.class);
	}

}
