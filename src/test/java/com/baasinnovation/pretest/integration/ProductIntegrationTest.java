package com.baasinnovation.pretest.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;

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
import com.baasinnovation.pretest.support.ProductTestClient;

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

	private ProductTestClient productTestClient;

	@BeforeEach
	void setUp() {
		authTestClient = new AuthTestClient(mockMvc, objectMapper);
		productTestClient = new ProductTestClient(mockMvc, objectMapper);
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
		Long productId = productTestClient.createAndReturnId(adminToken, """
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
	void listProductsEscapesKeywordLikeWildcards() throws Exception {
		String adminToken = authTestClient.adminToken();
		String userToken = authTestClient.userToken();
		Long percentProductId = productTestClient.createAndReturnId(adminToken, """
				{"name":"萬用%商品","price":100.00,"stockQuantity":3}
				""");
		Long underscoreProductId = productTestClient.createAndReturnId(adminToken, """
				{"name":"萬用_商品","price":100.00,"stockQuantity":3}
				""");
		Long backslashProductId = productTestClient.createAndReturnId(adminToken, """
				{"name":"萬用\\\\商品","price":100.00,"stockQuantity":3}
				""");
		Long normalProductId = productTestClient.createAndReturnId(adminToken, """
				{"name":"萬用X商品","price":100.00,"stockQuantity":3}
				""");

		assertThat(searchProductIds(userToken, "%"))
				.contains(percentProductId)
				.doesNotContain(normalProductId);
		assertThat(searchProductIds(userToken, "_"))
				.contains(underscoreProductId)
				.doesNotContain(normalProductId);
		assertThat(searchProductIds(userToken, "\\"))
				.contains(backslashProductId)
				.doesNotContain(normalProductId);
	}

	@Test
	void listProductsTreatsBlankKeywordAsNoKeyword() throws Exception {
		String token = authTestClient.userToken();

		JsonNode blankKeywordResponse = responseBodyFrom(mockMvc.perform(get("/api/products")
				.param("keyword", "   ")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isOk())
				.andReturn());
		JsonNode noKeywordResponse = responseBodyFrom(mockMvc.perform(get("/api/products")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isOk())
				.andReturn());

		assertThat(blankKeywordResponse).isEqualTo(noKeywordResponse);
	}

	@Test
	void listProductsWithTooLongKeywordShouldReturnValidationError() throws Exception {
		String token = authTestClient.userToken();

		mockMvc.perform(get("/api/products")
				.param("keyword", "a".repeat(101))
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
	}

	@Test
	void listProductsCanFilterByPriceRange() throws Exception {
		String adminToken = authTestClient.adminToken();
		String userToken = authTestClient.userToken();
		Long lowPriceProductId = productTestClient.createAndReturnId(adminToken, "價格區間商品 Low", "100.00", 3);
		Long middlePriceProductId = productTestClient.createAndReturnId(adminToken, "價格區間商品 Middle", "200.00", 3);
		Long highPriceProductId = productTestClient.createAndReturnId(adminToken, "價格區間商品 High", "300.00", 3);

		List<Long> productIds = productIdsFrom(mockMvc.perform(get("/api/products")
				.param("keyword", "價格區間商品")
				.param("minPrice", "150.00")
				.param("maxPrice", "250.00")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken))
				.andExpect(status().isOk())
				.andReturn());

		assertThat(productIds)
				.containsExactly(middlePriceProductId)
				.doesNotContain(lowPriceProductId, highPriceProductId);
	}

	@Test
	void listProductsWithInvalidPriceRangeShouldReturnValidationError() throws Exception {
		String token = authTestClient.userToken();

		mockMvc.perform(get("/api/products")
				.param("minPrice", "300.00")
				.param("maxPrice", "100.00")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
	}

	@Test
	void listProductsWithTooManyPriceFractionDigitsShouldReturnValidationError() throws Exception {
		String token = authTestClient.userToken();

		mockMvc.perform(get("/api/products")
				.param("minPrice", "10.001")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
	}

	@Test
	void listProductsWithNegativePriceShouldReturnValidationError() throws Exception {
		String token = authTestClient.userToken();

		mockMvc.perform(get("/api/products")
				.param("minPrice", "-1.00")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

		mockMvc.perform(get("/api/products")
				.param("maxPrice", "-1.00")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
	}

	@Test
	void listProductsCanFilterInStockOnly() throws Exception {
		String adminToken = authTestClient.adminToken();
		String userToken = authTestClient.userToken();
		Long outOfStockProductId = productTestClient.createAndReturnId(adminToken, "庫存篩選商品 Empty", "100.00", 0);
		Long inStockProductId = productTestClient.createAndReturnId(adminToken, "庫存篩選商品 Available", "100.00", 2);

		List<Long> productIds = productIdsFrom(mockMvc.perform(get("/api/products")
				.param("keyword", "庫存篩選商品")
				.param("inStockOnly", "true")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken))
				.andExpect(status().isOk())
				.andReturn());

		assertThat(productIds)
				.containsExactly(inStockProductId)
				.doesNotContain(outOfStockProductId);
	}

	@Test
	void listProductsCanSortByCreatedAtAndPrice() throws Exception {
		String adminToken = authTestClient.adminToken();
		String userToken = authTestClient.userToken();
		Long firstCreatedProductId = productTestClient.createAndReturnId(adminToken, "排序商品 Created First", "300.00", 3);
		Long secondCreatedProductId = productTestClient.createAndReturnId(adminToken, "排序商品 Created Second", "100.00", 3);
		Long thirdCreatedProductId = productTestClient.createAndReturnId(adminToken, "排序商品 Created Third", "200.00", 3);
		jdbcTemplate.update("""
				UPDATE products
				SET created_at = TIMESTAMPTZ '2026-01-01 00:00:00+00'
				WHERE id = ?
				""", firstCreatedProductId);
		jdbcTemplate.update("""
				UPDATE products
				SET created_at = TIMESTAMPTZ '2026-01-02 00:00:00+00'
				WHERE id = ?
				""", secondCreatedProductId);
		jdbcTemplate.update("""
				UPDATE products
				SET created_at = TIMESTAMPTZ '2026-01-03 00:00:00+00'
				WHERE id = ?
				""", thirdCreatedProductId);

		assertThat(searchProductIds(userToken, "排序商品", "created_desc"))
				.containsExactly(thirdCreatedProductId, secondCreatedProductId, firstCreatedProductId);
		assertThat(searchProductIds(userToken, "排序商品", "created_asc"))
				.containsExactly(firstCreatedProductId, secondCreatedProductId, thirdCreatedProductId);
		assertThat(searchProductIds(userToken, "排序商品", "price_desc"))
				.containsExactly(firstCreatedProductId, thirdCreatedProductId, secondCreatedProductId);
		assertThat(searchProductIds(userToken, "排序商品", "price_asc"))
				.containsExactly(secondCreatedProductId, thirdCreatedProductId, firstCreatedProductId);
	}

	@Test
	void listProductsWithInvalidSortShouldReturnValidationError() throws Exception {
		String token = authTestClient.userToken();

		mockMvc.perform(get("/api/products")
				.param("sort", "id_desc")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
	}

	@Test
	void listProductsSearchShouldExcludeSoftDeletedProducts() throws Exception {
		String adminToken = authTestClient.adminToken();
		Long productId = productTestClient.createAndReturnId(adminToken, "搜尋刪除商品", "100.00", 3);

		mockMvc.perform(delete("/api/admin/products/{id}", productId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isNoContent());

		assertThat(searchProductIds(adminToken, "搜尋刪除商品"))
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
		Long productId = productTestClient.createAndReturnId(adminToken, """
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
	void adminCreateProductShouldCreateAuditLog() throws Exception {
		String adminToken = authTestClient.adminToken();
		Long productId = productTestClient.createAndReturnId(adminToken, """
				{"name":"Audit 新增商品","description":"Audit 描述","price":500.00,"stockQuantity":8}
				""");

		JsonNode auditLog = firstAuditLog(adminToken, productId, "PRODUCT_CREATED");

		assertThat(auditLog.get("productId").asLong()).isEqualTo(productId);
		assertThat(auditLog.get("actorUsername").asText()).isEqualTo("admin");
		assertThat(auditLog.get("action").asText()).isEqualTo("PRODUCT_CREATED");
		assertThat(auditLog.get("createdAt").asText()).isNotBlank();
		assertThat(auditLog.at("/changes/name/before").isNull()).isTrue();
		assertThat(auditLog.at("/changes/name/after").asText()).isEqualTo("Audit 新增商品");
		assertThat(auditLog.at("/changes/description/before").isNull()).isTrue();
		assertThat(auditLog.at("/changes/description/after").asText()).isEqualTo("Audit 描述");
		assertThat(auditLog.at("/changes/price/before").isNull()).isTrue();
		assertThat(auditLog.at("/changes/price/after").decimalValue()).isEqualByComparingTo("500.00");
		assertThat(auditLog.at("/changes/stockQuantity/before").isNull()).isTrue();
		assertThat(auditLog.at("/changes/stockQuantity/after").asInt()).isEqualTo(8);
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
		Long productId = productTestClient.createAndReturnId(adminToken, """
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
	void adminPatchProductShouldCreateAuditLogOnlyForChangedFields() throws Exception {
		String adminToken = authTestClient.adminToken();
		Long productId = productTestClient.createAndReturnId(adminToken, """
				{"name":"Audit 待修改商品","description":"保留描述","price":199.00,"stockQuantity":5}
				""");

		mockMvc.perform(patch("/api/admin/products/{id}", productId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"name":"Audit 修改後商品","price":299.00}
						"""))
				.andExpect(status().isOk());

		JsonNode auditLog = firstAuditLog(adminToken, productId, "PRODUCT_UPDATED");
		JsonNode changes = auditLog.get("changes");

		assertThat(auditLog.get("actorUsername").asText()).isEqualTo("admin");
		assertThat(changes.at("/name/before").asText()).isEqualTo("Audit 待修改商品");
		assertThat(changes.at("/name/after").asText()).isEqualTo("Audit 修改後商品");
		assertThat(changes.at("/price/before").decimalValue()).isEqualByComparingTo("199.00");
		assertThat(changes.at("/price/after").decimalValue()).isEqualByComparingTo("299.00");
		assertThat(changes.has("description")).isFalse();
		assertThat(changes.has("stockQuantity")).isFalse();
	}

	@Test
	void patchProductWithoutActualChangesShouldNotCreateAuditLog() throws Exception {
		String adminToken = authTestClient.adminToken();
		Long productId = productTestClient.createAndReturnId(adminToken, """
				{"name":"Audit 無異動商品","price":100.00,"stockQuantity":5}
				""");
		Integer auditCountBefore = auditLogCount(productId, "PRODUCT_UPDATED");

		mockMvc.perform(patch("/api/admin/products/{id}", productId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"name":"Audit 無異動商品","price":100.0}
						"""))
				.andExpect(status().isOk());

		assertThat(auditLogCount(productId, "PRODUCT_UPDATED")).isEqualTo(auditCountBefore);
	}

	@Test
	void adminCanDecreaseAndIncreaseStockAtomically() throws Exception {
		String adminToken = authTestClient.adminToken();
		Long productId = productTestClient.createAndReturnId(adminToken, """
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
	void adminAdjustStockShouldCreateAuditLogWithBeforeAndAfterStockQuantity() throws Exception {
		String adminToken = authTestClient.adminToken();
		Long productId = productTestClient.createAndReturnId(adminToken, """
				{"name":"Audit 庫存商品","price":100.00,"stockQuantity":5}
				""");

		mockMvc.perform(patch("/api/admin/products/{id}/stock", productId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"delta":-2}
						"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.stockQuantity").value(3));

		JsonNode auditLog = firstAuditLog(adminToken, productId, "PRODUCT_STOCK_ADJUSTED");

		assertThat(auditLog.at("/changes/stockQuantity/before").asInt()).isEqualTo(5);
		assertThat(auditLog.at("/changes/stockQuantity/after").asInt()).isEqualTo(3);
	}

	@Test
	void adjustStockBelowZeroShouldReturnConflictAndKeepStockQuantity() throws Exception {
		String adminToken = authTestClient.adminToken();
		Long productId = productTestClient.createAndReturnId(adminToken, """
				{"name":"庫存不足商品","price":100.00,"stockQuantity":1}
				""");
		Integer auditCountBefore = auditLogCount(productId, "PRODUCT_STOCK_ADJUSTED");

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
		assertThat(auditLogCount(productId, "PRODUCT_STOCK_ADJUSTED")).isEqualTo(auditCountBefore);
	}

	@Test
	void adjustStockAboveMaxShouldReturnConflictAndKeepStockQuantity() throws Exception {
		String adminToken = authTestClient.adminToken();
		Long productId = productTestClient.createAndReturnId(adminToken, """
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
		Integer auditCountBefore = auditLogCount(productId, "PRODUCT_STOCK_ADJUSTED");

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

		assertThat(auditLogCount(productId, "PRODUCT_STOCK_ADJUSTED")).isEqualTo(auditCountBefore);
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
		Long productId = productTestClient.createAndReturnId(adminToken, """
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
		Long productId = productTestClient.createAndReturnId(adminToken, """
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

	@Test
	void adminSoftDeleteProductShouldCreateAuditLog() throws Exception {
		String adminToken = authTestClient.adminToken();
		Long productId = productTestClient.createAndReturnId(adminToken, """
				{"name":"Audit 刪除商品","price":100.00,"stockQuantity":3}
				""");

		mockMvc.perform(delete("/api/admin/products/{id}", productId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isNoContent());

		JsonNode auditLog = firstAuditLog(adminToken, productId, "PRODUCT_DELETED");

		assertThat(auditLog.at("/changes/deleted/before").asBoolean()).isFalse();
		assertThat(auditLog.at("/changes/deleted/after").asBoolean()).isTrue();
		assertThat(auditLog.at("/changes/deletedAt/before").isNull()).isTrue();
		assertThat(auditLog.at("/changes/deletedAt/after").asText()).isNotBlank();
	}

	@Test
	void adminCanQueryProductAuditLogsByProductIdAndAction() throws Exception {
		String adminToken = authTestClient.adminToken();
		Long firstProductId = productTestClient.createAndReturnId(adminToken, "Audit 查詢商品 A", "100.00", 3);
		Long secondProductId = productTestClient.createAndReturnId(adminToken, "Audit 查詢商品 B", "100.00", 3);

		mockMvc.perform(get("/api/admin/product-audit-logs")
				.param("productId", firstProductId.toString())
				.param("action", "PRODUCT_CREATED")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.items", hasSize(1)))
				.andExpect(jsonPath("$.items[0].productId").value(firstProductId))
				.andExpect(jsonPath("$.items[0].action").value("PRODUCT_CREATED"))
				.andExpect(jsonPath("$.page").value(1))
				.andExpect(jsonPath("$.size").value(20))
				.andExpect(jsonPath("$.totalPages").value(1));

		assertThat(auditLogCount(secondProductId, "PRODUCT_CREATED")).isEqualTo(1);
	}

	@Test
	void auditLogQueryShouldRequireAdminRole() throws Exception {
		String userToken = authTestClient.userToken();

		mockMvc.perform(get("/api/admin/product-audit-logs")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("AUTH_FORBIDDEN"));

		mockMvc.perform(get("/api/admin/product-audit-logs"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("AUTH_UNAUTHORIZED"));
	}

	@Test
	void auditLogQueryWithInvalidParamsShouldReturnValidationError() throws Exception {
		String adminToken = authTestClient.adminToken();

		mockMvc.perform(get("/api/admin/product-audit-logs")
				.param("action", "INVALID_ACTION")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

		mockMvc.perform(get("/api/admin/product-audit-logs")
				.param("page", "0")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

		mockMvc.perform(get("/api/admin/product-audit-logs")
				.param("size", "101")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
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

	private Integer auditLogCount(Long productId, String action) {
		return jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM product_audit_logs WHERE product_id = ? AND action = ?",
				Integer.class,
				productId,
				action);
	}

	private JsonNode firstAuditLog(String adminToken, Long productId, String action) throws Exception {
		JsonNode items = responseBodyFrom(mockMvc.perform(get("/api/admin/product-audit-logs")
				.param("productId", productId.toString())
				.param("action", action)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.items", hasSize(1)))
				.andReturn())
				.get("items");
		return items.get(0);
	}

	private List<Long> searchProductIds(String token, String keyword) throws Exception {
		return productIdsFrom(mockMvc.perform(get("/api/products")
				.param("keyword", keyword)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isOk())
				.andReturn());
	}

	private List<Long> searchProductIds(String token, String keyword, String sort) throws Exception {
		return productIdsFrom(mockMvc.perform(get("/api/products")
				.param("keyword", keyword)
				.param("sort", sort)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isOk())
				.andReturn());
	}

	private List<Long> productIdsFrom(MvcResult result) throws Exception {
		JsonNode items = responseBodyFrom(result).get("items");
		List<Long> productIds = new ArrayList<>();
		items.forEach(item -> productIds.add(item.get("id").asLong()));
		return productIds;
	}

	private JsonNode responseBodyFrom(MvcResult result) throws Exception {
		return objectMapper.readTree(result.getResponse().getContentAsString());
	}

}
