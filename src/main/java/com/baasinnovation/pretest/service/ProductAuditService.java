package com.baasinnovation.pretest.service;

import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.baasinnovation.pretest.dto.ProductAuditLogListResponse;
import com.baasinnovation.pretest.dto.ProductAuditLogResponse;
import com.baasinnovation.pretest.entity.ProductAuditAction;
import com.baasinnovation.pretest.entity.ProductAuditLog;
import com.baasinnovation.pretest.repository.ProductAuditLogRepository;

@Service
public class ProductAuditService {

	private final ProductAuditLogRepository productAuditLogRepository;

	public ProductAuditService(ProductAuditLogRepository productAuditLogRepository) {
		this.productAuditLogRepository = productAuditLogRepository;
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public void record(Long productId,
			String actorUsername,
			ProductAuditAction action,
			Map<String, Object> changes) {
		productAuditLogRepository.save(new ProductAuditLog(productId, actorUsername, action, changes));
	}

	@Transactional(readOnly = true)
	public ProductAuditLogListResponse listAuditLogs(Long productId, ProductAuditAction action, int page, int size) {
		PageRequest pageRequest = PageRequest.of(
				page - 1,
				size,
				Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
		Page<ProductAuditLog> auditLogs = findAuditLogs(productId, action, pageRequest);
		List<ProductAuditLogResponse> items = auditLogs.stream()
				.map(ProductAuditLogResponse::from)
				.toList();

		return new ProductAuditLogListResponse(items, page, size, auditLogs.getTotalPages());
	}

	private Page<ProductAuditLog> findAuditLogs(Long productId, ProductAuditAction action, PageRequest pageRequest) {
		if (productId != null && action != null) {
			return productAuditLogRepository.findByProductIdAndAction(productId, action, pageRequest);
		}
		if (productId != null) {
			return productAuditLogRepository.findByProductId(productId, pageRequest);
		}
		if (action != null) {
			return productAuditLogRepository.findByAction(action, pageRequest);
		}
		return productAuditLogRepository.findAll(pageRequest);
	}

}
