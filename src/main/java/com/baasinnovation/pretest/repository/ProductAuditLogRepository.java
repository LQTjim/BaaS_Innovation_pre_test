package com.baasinnovation.pretest.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.baasinnovation.pretest.entity.ProductAuditAction;
import com.baasinnovation.pretest.entity.ProductAuditLog;

public interface ProductAuditLogRepository extends JpaRepository<ProductAuditLog, Long> {

	Page<ProductAuditLog> findByProductId(Long productId, Pageable pageable);

	Page<ProductAuditLog> findByAction(ProductAuditAction action, Pageable pageable);

	Page<ProductAuditLog> findByProductIdAndAction(Long productId, ProductAuditAction action, Pageable pageable);

}
