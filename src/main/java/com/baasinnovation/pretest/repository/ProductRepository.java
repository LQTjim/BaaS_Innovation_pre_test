package com.baasinnovation.pretest.repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.baasinnovation.pretest.entity.Product;

public interface ProductRepository extends JpaRepository<Product, Long> {

	Optional<Product> findByIdAndDeletedFalse(Long id);

	boolean existsByIdAndDeletedFalse(Long id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			SELECT p
			FROM Product p
			WHERE p.id IN :ids
			  AND p.deleted = false
			ORDER BY p.id ASC
			""")
	List<Product> findActiveByIdInForUpdate(@Param("ids") Set<Long> ids);

}
