package com.baasinnovation.pretest.dto;

import java.time.Instant;
import java.util.Map;

import com.baasinnovation.pretest.entity.ProductAuditAction;
import com.baasinnovation.pretest.entity.ProductAuditLog;

public record ProductAuditLogResponse(
		Long id,
		Long productId,
		String actorUsername,
		ProductAuditAction action,
		Map<String, Object> changes,
		Instant createdAt) {

	public static ProductAuditLogResponse from(ProductAuditLog auditLog) {
		return new ProductAuditLogResponse(
				auditLog.getId(),
				auditLog.getProductId(),
				auditLog.getActorUsername(),
				auditLog.getAction(),
				auditLog.getChanges(),
				auditLog.getCreatedAt());
	}

}
