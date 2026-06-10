package com.baasinnovation.pretest.controller;

import java.net.URI;

import com.baasinnovation.pretest.dto.AdjustProductStockRequest;
import com.baasinnovation.pretest.dto.CreateProductRequest;
import com.baasinnovation.pretest.dto.ProductResponse;
import com.baasinnovation.pretest.dto.UpdateProductRequest;
import com.baasinnovation.pretest.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Admin Products", description = "管理員商品管理")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasRole('ADMIN')")
@RestController
@RequestMapping("/api/admin/products")
public class AdminProductController {

	private final ProductService productService;

	public AdminProductController(ProductService productService) {
		this.productService = productService;
	}

	@Operation(summary = "新增商品")
	@PostMapping
	public ResponseEntity<ProductResponse> createProduct(Authentication authentication,
			@Valid @RequestBody CreateProductRequest request) {
		ProductResponse response = productService.createProduct(authentication.getName(), request);
		return ResponseEntity
				.created(URI.create("/api/products/" + response.id()))
				.body(response);
	}

	@Operation(summary = "修改商品", description = "只修改商品基本資訊；庫存數量請使用 PATCH /api/admin/products/{id}/stock 調整。")
	@PatchMapping("/{id}")
	public ProductResponse updateProduct(Authentication authentication,
			@PathVariable Long id,
			@Valid @RequestBody UpdateProductRequest request) {
		return productService.updateProduct(authentication.getName(), id, request);
	}

	@Operation(summary = "調整商品庫存", description = "使用 delta 原子增減庫存；正數補庫存，負數扣庫存。")
	@PatchMapping("/{id}/stock")
	public ProductResponse adjustProductStock(Authentication authentication,
			@PathVariable Long id,
			@Valid @RequestBody AdjustProductStockRequest request) {
		return productService.adjustStock(authentication.getName(), id, request);
	}

	@Operation(summary = "刪除商品")
	@DeleteMapping("/{id}")
	public ResponseEntity<Void> deleteProduct(Authentication authentication,
			@PathVariable Long id) {
		productService.deleteProduct(authentication.getName(), id);
		return ResponseEntity.noContent().build();
	}

}
