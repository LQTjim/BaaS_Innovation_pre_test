package com.baasinnovation.pretest.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baasinnovation.pretest.dto.AdjustProductStockRequest;
import com.baasinnovation.pretest.dto.CreateProductRequest;
import com.baasinnovation.pretest.dto.ProductListResponse;
import com.baasinnovation.pretest.dto.ProductResponse;
import com.baasinnovation.pretest.dto.UpdateProductRequest;
import com.baasinnovation.pretest.entity.ProductAuditAction;
import com.baasinnovation.pretest.entity.Product;
import com.baasinnovation.pretest.exception.InvalidRequestException;
import com.baasinnovation.pretest.exception.ProductNotFoundException;
import com.baasinnovation.pretest.exception.StockUpdateRejectedException;
import com.baasinnovation.pretest.model.ProductSearchCriteria;
import com.baasinnovation.pretest.repository.ProductAdminStockJdbcRepository;
import com.baasinnovation.pretest.repository.ProductRepository;
import com.baasinnovation.pretest.repository.ProductSearchRepository;
import com.baasinnovation.pretest.repository.ProductStockAdjustmentResult;

@Service
public class ProductService {

	private static final int MAX_COUNT_LIMIT = 10_000;

	private static final int MAX_STOCK_QUANTITY = 1_000_000;

	private static final int MIN_STOCK_DELTA = -MAX_STOCK_QUANTITY;

	private final ProductRepository productRepository;

	private final ProductSearchRepository productSearchRepository;

	private final ProductAdminStockJdbcRepository productAdminStockJdbcRepository;

	private final ProductAuditService productAuditService;

	@PersistenceContext
	private EntityManager entityManager;

	public ProductService(ProductRepository productRepository,
			ProductSearchRepository productSearchRepository,
			ProductAdminStockJdbcRepository productAdminStockJdbcRepository,
			ProductAuditService productAuditService) {
		this.productRepository = productRepository;
		this.productSearchRepository = productSearchRepository;
		this.productAdminStockJdbcRepository = productAdminStockJdbcRepository;
		this.productAuditService = productAuditService;
	}

	@Transactional(readOnly = true)
	public ProductListResponse listProducts(String keyword,
			BigDecimal minPrice,
			BigDecimal maxPrice,
			boolean inStockOnly,
			String sort,
			int page,
			int size) {
		ProductSearchCriteria criteria = new ProductSearchCriteria(
				keyword,
				minPrice,
				maxPrice,
				inStockOnly,
				sort,
				page,
				size);
		validateSearchCriteria(criteria);
		validatePageWithinCountLimit(criteria.page(), criteria.size());

		List<ProductResponse> items = productSearchRepository.search(criteria)
				.stream()
				.map(ProductResponse::from)
				.toList();

		long cappedTotal = productSearchRepository.countUpTo(criteria, MAX_COUNT_LIMIT);
		int totalPages = calculateTotalPages(cappedTotal, criteria.size());

		return new ProductListResponse(items, criteria.page(), criteria.size(), totalPages);
	}

	@Transactional(readOnly = true)
	public ProductResponse getProduct(Long id) {
		return ProductResponse.from(findActiveProduct(id));
	}

	@Transactional
	public ProductResponse createProduct(String actorUsername, CreateProductRequest request) {
		Product product = new Product(
				request.name(),
				request.description(),
				request.price(),
				request.stockQuantity());
		Product savedProduct = productRepository.saveAndFlush(product);
		productAuditService.record(
				savedProduct.getId(),
				actorUsername,
				ProductAuditAction.PRODUCT_CREATED,
				createdChanges(savedProduct));

		return ProductResponse.from(savedProduct);
	}

	@Transactional
	public ProductResponse updateProduct(String actorUsername, Long id, UpdateProductRequest request) {
		Product product = findActiveProduct(id);
		ProductSnapshot before = ProductSnapshot.from(product);

		if (request.name() != null) {
			product.updateName(request.name());
		}
		if (request.description() != null) {
			product.updateDescription(request.description());
		}
		if (request.price() != null) {
			product.updatePrice(request.price());
		}

		Product savedProduct = productRepository.saveAndFlush(product);
		Map<String, Object> changes = diff(before, ProductSnapshot.from(savedProduct));
		if (!changes.isEmpty()) {
			productAuditService.record(
					savedProduct.getId(),
					actorUsername,
					ProductAuditAction.PRODUCT_UPDATED,
					changes);
		}

		return ProductResponse.from(savedProduct);
	}

	@Transactional
	public ProductResponse adjustStock(String actorUsername, Long id, AdjustProductStockRequest request) {
		ProductStockAdjustmentResult result = productAdminStockJdbcRepository.adjustStock(
				id,
				request.delta(),
				MIN_STOCK_DELTA,
				MAX_STOCK_QUANTITY)
				.orElse(null);

		if (result == null) {
			if (!productRepository.existsByIdAndDeletedFalse(id)) {
				throw new ProductNotFoundException();
			}
			throw new StockUpdateRejectedException();
		}

		productAuditService.record(
				id,
				actorUsername,
				ProductAuditAction.PRODUCT_STOCK_ADJUSTED,
				stockChanges(result.beforeStock(), result.afterStock()));

		entityManager.clear();
		return ProductResponse.from(findActiveProduct(id));
	}

	@Transactional
	public void deleteProduct(String actorUsername, Long id) {
		Product product = findActiveProduct(id);
		ProductSnapshot before = ProductSnapshot.from(product);
		Instant deletedAt = Instant.now();
		product.softDelete(deletedAt);
		productRepository.flush();
		productAuditService.record(
				product.getId(),
				actorUsername,
				ProductAuditAction.PRODUCT_DELETED,
				diff(before, ProductSnapshot.from(product)));
	}

	private Product findActiveProduct(Long id) {
		return productRepository.findByIdAndDeletedFalse(id)
				.orElseThrow(ProductNotFoundException::new);
	}

	private void validateSearchCriteria(ProductSearchCriteria criteria) {
		BigDecimal minPrice = criteria.minPrice();
		BigDecimal maxPrice = criteria.maxPrice();
		if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
			throw new InvalidRequestException();
		}
	}

	private void validatePageWithinCountLimit(int page, int size) {
		long requestedWindowEnd = (long) page * size;
		if (requestedWindowEnd > MAX_COUNT_LIMIT) {
			throw new InvalidRequestException();
		}
	}

	private int calculateTotalPages(long total, int size) {
		if (total == 0) {
			return 0;
		}

		return (int) Math.ceil((double) total / size);
	}

	private Map<String, Object> createdChanges(Product product) {
		Map<String, Object> changes = new LinkedHashMap<>();
		putChange(changes, "name", null, product.getName());
		putChange(changes, "description", null, product.getDescription());
		putChange(changes, "price", null, product.getPrice());
		putChange(changes, "stockQuantity", null, product.getStockQuantity());
		return changes;
	}

	private Map<String, Object> stockChanges(int beforeStock, int afterStock) {
		Map<String, Object> changes = new LinkedHashMap<>();
		putChange(changes, "stockQuantity", beforeStock, afterStock);
		return changes;
	}

	private Map<String, Object> diff(ProductSnapshot before, ProductSnapshot after) {
		Map<String, Object> changes = new LinkedHashMap<>();
		putChangedValue(changes, "name", before.name(), after.name());
		putChangedValue(changes, "description", before.description(), after.description());
		putChangedValue(changes, "price", before.price(), after.price());
		putChangedValue(changes, "stockQuantity", before.stockQuantity(), after.stockQuantity());
		putChangedValue(changes, "deleted", before.deleted(), after.deleted());
		putChangedValue(changes, "deletedAt", before.deletedAt(), after.deletedAt());
		return changes;
	}

	private void putChangedValue(Map<String, Object> changes, String field, Object before, Object after) {
		if (!sameValue(before, after)) {
			putChange(changes, field, before, after);
		}
	}

	private boolean sameValue(Object before, Object after) {
		if (before instanceof BigDecimal beforeDecimal && after instanceof BigDecimal afterDecimal) {
			return beforeDecimal.compareTo(afterDecimal) == 0;
		}
		return Objects.equals(before, after);
	}

	private void putChange(Map<String, Object> changes, String field, Object before, Object after) {
		Map<String, Object> valueChange = new LinkedHashMap<>();
		valueChange.put("before", jsonValue(before));
		valueChange.put("after", jsonValue(after));
		changes.put(field, valueChange);
	}

	private Object jsonValue(Object value) {
		if (value instanceof Instant instant) {
			return instant.toString();
		}
		return value;
	}

	private record ProductSnapshot(
			String name,
			String description,
			BigDecimal price,
			int stockQuantity,
			boolean deleted,
			Instant deletedAt) {

		private static ProductSnapshot from(Product product) {
			return new ProductSnapshot(
					product.getName(),
					product.getDescription(),
					product.getPrice(),
					product.getStockQuantity(),
					product.isDeleted(),
					product.getDeletedAt());
		}
	}

}
