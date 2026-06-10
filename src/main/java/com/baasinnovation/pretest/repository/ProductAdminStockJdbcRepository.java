package com.baasinnovation.pretest.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ProductAdminStockJdbcRepository {

	private final NamedParameterJdbcTemplate jdbcTemplate;

	public ProductAdminStockJdbcRepository(NamedParameterJdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	public Optional<ProductStockAdjustmentResult> adjustStock(Long productId,
			int delta,
			int minDelta,
			int maxStockQuantity) {
		MapSqlParameterSource parameters = new MapSqlParameterSource()
				.addValue("productId", productId)
				.addValue("delta", delta)
				.addValue("minDelta", minDelta)
				.addValue("maxStockQuantity", maxStockQuantity);

		List<ProductStockAdjustmentResult> results = jdbcTemplate.query("""
				UPDATE products
				SET stock_quantity = stock_quantity + :delta,
				    updated_at = NOW()
				WHERE id = :productId
				  AND deleted = FALSE
				  AND :delta <> 0
				  AND :delta BETWEEN :minDelta AND :maxStockQuantity
				  AND stock_quantity BETWEEN 0 AND :maxStockQuantity
				  AND stock_quantity + :delta BETWEEN 0 AND :maxStockQuantity
				RETURNING stock_quantity - :delta AS before_stock,
				          stock_quantity AS after_stock
				""", parameters, (resultSet, rowNumber) -> new ProductStockAdjustmentResult(
				resultSet.getInt("before_stock"),
				resultSet.getInt("after_stock")));

		return results.stream().findFirst();
	}

}
