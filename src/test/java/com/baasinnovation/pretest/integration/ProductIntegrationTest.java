package com.baasinnovation.pretest.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import org.springframework.transaction.annotation.Transactional;

import com.baasinnovation.pretest.support.AuthTestClient;
import com.baasinnovation.pretest.support.PostgresIntegrationTest;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProductIntegrationTest extends PostgresIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	private AuthTestClient authTestClient;

	@BeforeEach
	void setUp() {
		authTestClient = new AuthTestClient(mockMvc, objectMapper);
	}

	@Test
	void shouldRunProductMigrationAndSeedActiveProducts() {
		Integer activeProductCount = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM products WHERE deleted = FALSE AND deleted_at IS NULL",
				Integer.class);

		assertThat(activeProductCount).isGreaterThan(0);
	}

	@Test
	void userCanListProductsWithDefaultPagination() throws Exception {
		String token = authTestClient.userToken();

		mockMvc.perform(get("/api/products")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.items.length()").value(greaterThan(0)))
				.andExpect(jsonPath("$.page").value(1))
				.andExpect(jsonPath("$.size").value(20))
				.andExpect(jsonPath("$.totalPages").value(greaterThan(0)));
	}

	@Test
	void adminCanListProducts() throws Exception {
		String token = authTestClient.adminToken();

		mockMvc.perform(get("/api/products")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.items.length()").value(greaterThan(0)));
	}

	@Test
	void listProductsWithoutTokenShouldReturnUnauthorized() throws Exception {
		mockMvc.perform(get("/api/products"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("AUTH_UNAUTHORIZED"));
	}

	@Test
	void listProductsWithInvalidPageShouldReturnValidationError() throws Exception {
		String token = authTestClient.userToken();

		mockMvc.perform(get("/api/products")
				.param("page", "0")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
	}

	@Test
	void listProductsWithTooLargeSizeShouldReturnValidationError() throws Exception {
		String token = authTestClient.userToken();

		mockMvc.perform(get("/api/products")
				.param("size", "101")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
	}

	@Test
	void listProductsWithMaxAllowedPageWindowShouldReturnOk() throws Exception {
		String token = authTestClient.userToken();

		mockMvc.perform(get("/api/products")
				.param("page", "500")
				.param("size", "20")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.page").value(500))
				.andExpect(jsonPath("$.size").value(20));
	}

	@Test
	void listProductsWithTooDeepPageShouldReturnValidationError() throws Exception {
		String token = authTestClient.userToken();

		mockMvc.perform(get("/api/products")
				.param("page", "501")
				.param("size", "20")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
	}

	@Test
	void listProductsShouldExcludeSoftDeletedProducts() throws Exception {
		String adminToken = authTestClient.adminToken();
		Long productId = createProductAndReturnId(adminToken, """
				{"name":"暫刪商品","price":100.00,"stockQuantity":3}
				""");

		mockMvc.perform(delete("/api/admin/products/{id}", productId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isNoContent());

		MvcResult result = mockMvc.perform(get("/api/products")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isOk())
				.andReturn();

		JsonNode items = objectMapper.readTree(result.getResponse().getContentAsString()).get("items");
		assertThat(items)
				.extracting(item -> item.get("id").asLong())
				.doesNotContain(productId);
	}

	@Test
	void userCanGetProductDetail() throws Exception {
		String token = authTestClient.userToken();
		Long productId = firstActiveProductId();

		mockMvc.perform(get("/api/products/{id}", productId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(productId))
				.andExpect(jsonPath("$.name").isNotEmpty());
	}

	@Test
	void getUnknownProductShouldReturnNotFound() throws Exception {
		String token = authTestClient.userToken();

		mockMvc.perform(get("/api/products/{id}", -1L)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("PRODUCT_NOT_FOUND"))
				.andExpect(jsonPath("$.message").value("商品不存在"));
	}

	@Test
	void getSoftDeletedProductShouldReturnNotFound() throws Exception {
		String adminToken = authTestClient.adminToken();
		Long productId = createProductAndReturnId(adminToken, """
				{"name":"詳情刪除商品","price":100.00,"stockQuantity":3}
				""");

		mockMvc.perform(delete("/api/admin/products/{id}", productId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/products/{id}", productId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("PRODUCT_NOT_FOUND"));
	}

	@Test
	void adminCanCreateProduct() throws Exception {
		String adminToken = authTestClient.adminToken();

		mockMvc.perform(post("/api/admin/products")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"name":"新增商品","description":"新增商品描述","price":500.00,"stockQuantity":8}
						"""))
				.andExpect(status().isCreated())
				.andExpect(header().string(HttpHeaders.LOCATION, startsWith("/api/products/")))
				.andExpect(jsonPath("$.name").value("新增商品"))
				.andExpect(jsonPath("$.description").value("新增商品描述"))
				.andExpect(jsonPath("$.price").value(500.00))
				.andExpect(jsonPath("$.stockQuantity").value(8));
	}

	@Test
	void userCannotCreatePatchOrDeleteProduct() throws Exception {
		String userToken = authTestClient.userToken();
		Long productId = firstActiveProductId();

		mockMvc.perform(post("/api/admin/products")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"name":"禁止新增","price":100.00,"stockQuantity":1}
						"""))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));

		mockMvc.perform(patch("/api/admin/products/{id}", productId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"name":"禁止修改"}
						"""))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));

		mockMvc.perform(patch("/api/admin/products/{id}/stock", productId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"delta":1}
						"""))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));

		mockMvc.perform(delete("/api/admin/products/{id}", productId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));
	}

	@Test
	void adminCanPatchPartialFieldsWithoutOverwritingStockQuantity() throws Exception {
		String adminToken = authTestClient.adminToken();
		Long productId = createProductAndReturnId(adminToken, """
				{"name":"待修改商品","description":"保留描述","price":199.00,"stockQuantity":5}
				""");

		mockMvc.perform(patch("/api/admin/products/{id}", productId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"name":"修改後商品","stockQuantity":0}
						"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(productId))
				.andExpect(jsonPath("$.name").value("修改後商品"))
				.andExpect(jsonPath("$.description").value("保留描述"))
				.andExpect(jsonPath("$.price").value(199.00))
				.andExpect(jsonPath("$.stockQuantity").value(5));
	}

	@Test
	void adminCanDecreaseAndIncreaseStockAtomically() throws Exception {
		String adminToken = authTestClient.adminToken();
		Long productId = createProductAndReturnId(adminToken, """
				{"name":"庫存調整商品","price":100.00,"stockQuantity":5}
				""");

		mockMvc.perform(patch("/api/admin/products/{id}/stock", productId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"delta":-2}
						"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(productId))
				.andExpect(jsonPath("$.stockQuantity").value(3));

		mockMvc.perform(patch("/api/admin/products/{id}/stock", productId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"delta":5}
						"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(productId))
				.andExpect(jsonPath("$.stockQuantity").value(8));

		assertThat(stockQuantityOf(productId)).isEqualTo(8);
	}

	@Test
	void adjustStockBelowZeroShouldReturnConflictAndKeepStockQuantity() throws Exception {
		String adminToken = authTestClient.adminToken();
		Long productId = createProductAndReturnId(adminToken, """
				{"name":"庫存不足商品","price":100.00,"stockQuantity":1}
				""");

		mockMvc.perform(patch("/api/admin/products/{id}/stock", productId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"delta":-2}
						"""))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("STOCK_UPDATE_REJECTED"))
				.andExpect(jsonPath("$.message").value("庫存調整失敗"));

		assertThat(stockQuantityOf(productId)).isEqualTo(1);
	}

	@Test
	void adjustStockAboveMaxShouldReturnConflictAndKeepStockQuantity() throws Exception {
		String adminToken = authTestClient.adminToken();
		Long productId = createProductAndReturnId(adminToken, """
				{"name":"庫存上限商品","price":100.00,"stockQuantity":999999}
				""");

		mockMvc.perform(patch("/api/admin/products/{id}/stock", productId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"delta":2}
						"""))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("STOCK_UPDATE_REJECTED"));

		assertThat(stockQuantityOf(productId)).isEqualTo(999999);
	}

	@Test
	void adjustStockWithInvalidDeltaShouldReturnValidationError() throws Exception {
		String adminToken = authTestClient.adminToken();
		Long productId = firstActiveProductId();

		mockMvc.perform(patch("/api/admin/products/{id}/stock", productId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"delta":0}
						"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

		mockMvc.perform(patch("/api/admin/products/{id}/stock", productId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"delta":null}
						"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

		mockMvc.perform(patch("/api/admin/products/{id}/stock", productId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"delta":1000001}
						"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
	}

	@Test
	void adjustStockForUnknownProductShouldReturnNotFound() throws Exception {
		String adminToken = authTestClient.adminToken();

		mockMvc.perform(patch("/api/admin/products/{id}/stock", -1L)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"delta":1}
						"""))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("PRODUCT_NOT_FOUND"));
	}

	@Test
	void adjustStockForSoftDeletedProductShouldReturnNotFound() throws Exception {
		String adminToken = authTestClient.adminToken();
		Long productId = createProductAndReturnId(adminToken, """
				{"name":"刪除後調庫存商品","price":100.00,"stockQuantity":3}
				""");

		mockMvc.perform(delete("/api/admin/products/{id}", productId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isNoContent());

		mockMvc.perform(patch("/api/admin/products/{id}/stock", productId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"delta":1}
						"""))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("PRODUCT_NOT_FOUND"));
	}

	@Test
	void adminCanSoftDeleteProduct() throws Exception {
		String adminToken = authTestClient.adminToken();
		Long productId = createProductAndReturnId(adminToken, """
				{"name":"刪除商品","price":100.00,"stockQuantity":3}
				""");

		mockMvc.perform(delete("/api/admin/products/{id}", productId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isNoContent());

		Boolean deleted = jdbcTemplate.queryForObject(
				"SELECT deleted FROM products WHERE id = ?",
				Boolean.class,
				productId);
		Integer deletedAtCount = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM products WHERE id = ? AND deleted_at IS NOT NULL",
				Integer.class,
				productId);

		assertThat(deleted).isTrue();
		assertThat(deletedAtCount).isEqualTo(1);
	}

	private Long createProductAndReturnId(String token, String requestBody) throws Exception {
		MvcResult result = mockMvc.perform(post("/api/admin/products")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(requestBody))
				.andExpect(status().isCreated())
				.andReturn();

		return objectMapper.readTree(result.getResponse().getContentAsString())
				.get("id")
				.asLong();
	}

	private Long firstActiveProductId() {
		return jdbcTemplate.queryForObject(
				"SELECT id FROM products WHERE deleted = FALSE ORDER BY id DESC LIMIT 1",
				Long.class);
	}

	private Integer stockQuantityOf(Long productId) {
		return jdbcTemplate.queryForObject(
				"SELECT stock_quantity FROM products WHERE id = ?",
				Integer.class,
				productId);
	}

}
