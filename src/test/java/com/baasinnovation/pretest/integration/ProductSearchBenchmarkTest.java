package com.baasinnovation.pretest.integration;

import java.util.List;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import com.baasinnovation.pretest.support.AuthTestClient;
import com.baasinnovation.pretest.support.PostgresIntegrationTest;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfSystemProperty(named = "benchmark", matches = "true")
class ProductSearchBenchmarkTest extends PostgresIntegrationTest {

	private static final int PRODUCT_COUNT = 1_000_000;

	private static final int WARMUP_RUNS = 3;

	private static final int MEASUREMENT_RUNS = 5;

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Test
	void benchmarkProductNameSearch() throws Exception {
		String token = new AuthTestClient(mockMvc, objectMapper).userToken();

		resetBenchmarkProducts();
		insertBenchmarkProducts();
		jdbcTemplate.execute("ANALYZE products");

		runBenchmarkCase(token,
				"narrow keyword",
				"/api/products?keyword=500000&page=1&size=20",
				"""
						EXPLAIN (ANALYZE, BUFFERS)
						SELECT id, name, description, price, stock_quantity, created_at, updated_at
						FROM products
						WHERE deleted = FALSE
						  AND LOWER(name) LIKE ? ESCAPE '\\'
						ORDER BY created_at DESC, id DESC
						LIMIT 20 OFFSET 0
						""",
				"%" + escapeLike("500000") + "%");
		runBenchmarkCase(token,
				"common keyword",
				"/api/products?keyword=Benchmark&page=1&size=20",
				"""
						EXPLAIN (ANALYZE, BUFFERS)
						SELECT id, name, description, price, stock_quantity, created_at, updated_at
						FROM products
						WHERE deleted = FALSE
						  AND LOWER(name) LIKE ? ESCAPE '\\'
						ORDER BY created_at DESC, id DESC
						LIMIT 20 OFFSET 0
						""",
				"%" + escapeLike("benchmark") + "%");
		runBenchmarkCase(token,
				"short keyword",
				"/api/products?keyword=5&page=1&size=20",
				"""
						EXPLAIN (ANALYZE, BUFFERS)
						SELECT id, name, description, price, stock_quantity, created_at, updated_at
						FROM products
						WHERE deleted = FALSE
						  AND LOWER(name) LIKE ? ESCAPE '\\'
						ORDER BY created_at DESC, id DESC
						LIMIT 20 OFFSET 0
						""",
				"%" + escapeLike("5") + "%");
		runBenchmarkCase(token,
				"price range with price sort",
				"/api/products?minPrice=100&maxPrice=500&sort=price_asc&page=1&size=20",
				"""
						EXPLAIN (ANALYZE, BUFFERS)
						SELECT id, name, description, price, stock_quantity, created_at, updated_at
						FROM products
						WHERE deleted = FALSE
						  AND price >= 100
						  AND price <= 500
						ORDER BY price ASC, id ASC
						LIMIT 20 OFFSET 0
						""");
		runBenchmarkCase(token,
				"keyword with price range",
				"/api/products?keyword=Benchmark&minPrice=100&maxPrice=500&page=1&size=20",
				"""
						EXPLAIN (ANALYZE, BUFFERS)
						SELECT id, name, description, price, stock_quantity, created_at, updated_at
						FROM products
						WHERE deleted = FALSE
						  AND LOWER(name) LIKE ? ESCAPE '\\'
						  AND price >= 100
						  AND price <= 500
						ORDER BY created_at DESC, id DESC
						LIMIT 20 OFFSET 0
						""",
				"%" + escapeLike("benchmark") + "%");
		runBenchmarkCase(token,
				"keyword with stock and price sort",
				"/api/products?keyword=Benchmark&inStockOnly=true&sort=price_desc&page=1&size=20",
				"""
						EXPLAIN (ANALYZE, BUFFERS)
						SELECT id, name, description, price, stock_quantity, created_at, updated_at
						FROM products
						WHERE deleted = FALSE
						  AND LOWER(name) LIKE ? ESCAPE '\\'
						  AND stock_quantity > 0
						ORDER BY price DESC, id DESC
						LIMIT 20 OFFSET 0
						""",
				"%" + escapeLike("benchmark") + "%");
	}

	private void resetBenchmarkProducts() {
		jdbcTemplate.execute("TRUNCATE TABLE products RESTART IDENTITY CASCADE");
	}

	private void insertBenchmarkProducts() {
		long startedAt = System.nanoTime();
		jdbcTemplate.update("""
				INSERT INTO products (name, description, price, stock_quantity, created_at, updated_at)
				SELECT
				    'Benchmark 商品 ' || series.product_number,
				    'Benchmark description ' || series.product_number,
				    (((series.product_number % 100000) + 1)::numeric / 100)::numeric(12, 2),
				    (series.product_number % 11)::integer,
				    NOW() - (series.product_number || ' seconds')::interval,
				    NOW()
				FROM generate_series(1, ?) AS series(product_number)
				""", PRODUCT_COUNT);
		System.out.printf("Inserted %,d benchmark products in %d ms%n",
				PRODUCT_COUNT,
				elapsedMillis(startedAt));
	}

	private void runBenchmarkCase(String token, String label, String requestPath, String explainSql, Object... args)
			throws Exception {
		for (int i = 0; i < WARMUP_RUNS; i++) {
			performSearch(token, requestPath);
		}

		long totalMillis = 0;
		for (int i = 0; i < MEASUREMENT_RUNS; i++) {
			long startedAt = System.nanoTime();
			performSearch(token, requestPath);
			totalMillis += elapsedMillis(startedAt);
		}

		System.out.printf("[%s] average API search time: %d ms (%s)%n",
				label,
				totalMillis / MEASUREMENT_RUNS,
				requestPath);
		printExplainAnalyze(label, explainSql, args);
	}

	private void performSearch(String token, String requestPath) throws Exception {
		mockMvc.perform(get(requestPath)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isOk())
				.andReturn();
	}

	private void printExplainAnalyze(String label, String explainSql, Object... args) {
		List<String> planLines = jdbcTemplate.queryForList(explainSql, String.class, args);

		System.out.printf("EXPLAIN ANALYZE for [%s]:%n%s%n",
				label,
				String.join(System.lineSeparator(), planLines));
	}

	private long elapsedMillis(long startedAt) {
		return (System.nanoTime() - startedAt) / 1_000_000;
	}

	private String escapeLike(String value) {
		return value
				.replace("\\", "\\\\")
				.replace("%", "\\%")
				.replace("_", "\\_");
	}

}
