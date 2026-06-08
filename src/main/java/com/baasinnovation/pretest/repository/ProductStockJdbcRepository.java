package com.baasinnovation.pretest.repository;

import java.util.Map;
import java.util.StringJoiner;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ProductStockJdbcRepository {

	private final NamedParameterJdbcTemplate jdbcTemplate;

	public ProductStockJdbcRepository(NamedParameterJdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	public int decrementStockQuantities(Map<Long, Integer> quantitiesByProductId) {
		StringJoiner valuesSql = new StringJoiner(", ");
		MapSqlParameterSource parameters = new MapSqlParameterSource();

		int index = 0;
		for (Map.Entry<Long, Integer> entry : quantitiesByProductId.entrySet()) {
			String productIdParameter = "productId" + index;
			String quantityParameter = "quantity" + index;
			valuesSql.add("(:" + productIdParameter + ", :" + quantityParameter + ")");
			parameters.addValue(productIdParameter, entry.getKey());
			parameters.addValue(quantityParameter, entry.getValue());
			index++;
		}

		String sql = """
				UPDATE products p
				SET stock_quantity = p.stock_quantity - requested.quantity,
				    updated_at = CURRENT_TIMESTAMP
				FROM (
				    VALUES %s
				) AS requested(product_id, quantity)
				WHERE p.id = requested.product_id
				  AND p.deleted = FALSE
				  AND p.stock_quantity >= requested.quantity
				""".formatted(valuesSql);

		return jdbcTemplate.update(sql, parameters);
	}

}
