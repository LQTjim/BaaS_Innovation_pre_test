package com.baasinnovation.pretest.controller;

import java.math.BigDecimal;

import com.baasinnovation.pretest.dto.ProductListResponse;
import com.baasinnovation.pretest.dto.ProductResponse;
import com.baasinnovation.pretest.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.baasinnovation.pretest.validation.ValidProductSort;

@Tag(name = "Products", description = "商品查詢")
@SecurityRequirement(name = "bearerAuth")
@Validated
@RestController
@RequestMapping("/api/products")
public class ProductController {

	private final ProductService productService;

	public ProductController(ProductService productService) {
		this.productService = productService;
	}

	@Operation(summary = "查詢商品列表")
	@GetMapping
	public ProductListResponse listProducts(
			@RequestParam(required = false) @Size(max = 100) String keyword,
			@RequestParam(required = false) @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal minPrice,
			@RequestParam(required = false) @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal maxPrice,
			@RequestParam(defaultValue = "false") boolean inStockOnly,
			@RequestParam(defaultValue = "created_desc")
			@ValidProductSort String sort,
			@RequestParam(defaultValue = "1") @Min(1) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return productService.listProducts(
				keyword,
				minPrice,
				maxPrice,
				inStockOnly,
				sort,
				page,
				size);
	}

	@Operation(summary = "查詢單一商品詳情")
	@GetMapping("/{id}")
	public ProductResponse getProduct(@PathVariable Long id) {
		return productService.getProduct(id);
	}

}
