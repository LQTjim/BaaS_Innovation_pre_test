package com.baasinnovation.pretest.dto;

import java.util.List;

public record ProductAuditLogListResponse(
		List<ProductAuditLogResponse> items,
		int page,
		int size,
		int totalPages) {
}
