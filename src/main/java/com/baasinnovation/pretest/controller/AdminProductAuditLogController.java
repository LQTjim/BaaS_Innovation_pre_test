package com.baasinnovation.pretest.controller;

import com.baasinnovation.pretest.dto.ProductAuditLogListResponse;
import com.baasinnovation.pretest.entity.ProductAuditAction;
import com.baasinnovation.pretest.service.ProductAuditService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Product Audit Logs", description = "商品操作日誌")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasRole('ADMIN')")
@Validated
@RestController
@RequestMapping("/api/admin/product-audit-logs")
public class AdminProductAuditLogController {

	private final ProductAuditService productAuditService;

	public AdminProductAuditLogController(ProductAuditService productAuditService) {
		this.productAuditService = productAuditService;
	}

	@Operation(summary = "查詢商品操作日誌")
	@GetMapping
	public ProductAuditLogListResponse listAuditLogs(
			@RequestParam(required = false) @Min(1) Long productId,
			@RequestParam(required = false) ProductAuditAction action,
			@RequestParam(defaultValue = "1") @Min(1) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return productAuditService.listAuditLogs(productId, action, page, size);
	}

}
