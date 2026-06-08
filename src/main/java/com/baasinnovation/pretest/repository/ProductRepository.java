package com.baasinnovation.pretest.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.baasinnovation.pretest.entity.Product;

public interface ProductRepository extends JpaRepository<Product, Long> {

	List<Product> findByDeletedFalse(Pageable pageable);

	Optional<Product> findByIdAndDeletedFalse(Long id);

	boolean existsByIdAndDeletedFalse(Long id);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query(value = """
			UPDATE products
			SET stock_quantity = stock_quantity + :delta,
			    updated_at = CURRENT_TIMESTAMP
			WHERE id = :id
			  AND deleted = FALSE
			  AND :delta <> 0
			  AND :delta BETWEEN :minDelta AND :maxStockQuantity
			  AND stock_quantity BETWEEN 0 AND :maxStockQuantity
			  AND stock_quantity + :delta BETWEEN 0 AND :maxStockQuantity
			""", nativeQuery = true)
	int adjustStockAtomically(@Param("id") Long id,
			@Param("delta") int delta,
			@Param("minDelta") int minDelta,
			@Param("maxStockQuantity") int maxStockQuantity);

	@Query(value = """
			SELECT COUNT(*)
			FROM (
			    SELECT 1
			    FROM products
			    WHERE deleted = FALSE
			    LIMIT :limit
			) counted_products
			""", nativeQuery = true)
	long countActiveProductsUpTo(@Param("limit") int limit);

}
