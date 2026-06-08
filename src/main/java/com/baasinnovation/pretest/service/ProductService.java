package com.baasinnovation.pretest.service;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baasinnovation.pretest.dto.AdjustProductStockRequest;
import com.baasinnovation.pretest.dto.CreateProductRequest;
import com.baasinnovation.pretest.dto.ProductListResponse;
import com.baasinnovation.pretest.dto.ProductResponse;
import com.baasinnovation.pretest.dto.UpdateProductRequest;
import com.baasinnovation.pretest.entity.Product;
import com.baasinnovation.pretest.exception.InvalidRequestException;
import com.baasinnovation.pretest.exception.ProductNotFoundException;
import com.baasinnovation.pretest.exception.StockUpdateRejectedException;
import com.baasinnovation.pretest.repository.ProductRepository;

@Service
public class ProductService {

	private static final int MAX_COUNT_LIMIT = 10_000;

	private static final int MAX_STOCK_QUANTITY = 1_000_000;

	private static final int MIN_STOCK_DELTA = -MAX_STOCK_QUANTITY;

	private final ProductRepository productRepository;

	public ProductService(ProductRepository productRepository) {
		this.productRepository = productRepository;
	}

	@Transactional(readOnly = true)
	public ProductListResponse listProducts(int page, int size) {
		validatePageWithinCountLimit(page, size);

		PageRequest pageRequest = PageRequest.of(
				page - 1,
				size,
				Sort.by(Sort.Direction.DESC, "id"));

		List<ProductResponse> items = productRepository.findByDeletedFalse(pageRequest)
				.stream()
				.map(ProductResponse::from)
				.toList();

		long cappedTotal = productRepository.countActiveProductsUpTo(MAX_COUNT_LIMIT);
		int totalPages = calculateTotalPages(cappedTotal, size);

		return new ProductListResponse(items, page, size, totalPages);
	}

	@Transactional(readOnly = true)
	public ProductResponse getProduct(Long id) {
		return ProductResponse.from(findActiveProduct(id));
	}

	@Transactional
	public ProductResponse createProduct(CreateProductRequest request) {
		Product product = new Product(
				request.name(),
				request.description(),
				request.price(),
				request.stockQuantity());

		return ProductResponse.from(productRepository.save(product));
	}

	@Transactional
	public ProductResponse updateProduct(Long id, UpdateProductRequest request) {
		Product product = findActiveProduct(id);

		if (request.name() != null) {
			product.updateName(request.name());
		}
		if (request.description() != null) {
			product.updateDescription(request.description());
		}
		if (request.price() != null) {
			product.updatePrice(request.price());
		}

		return ProductResponse.from(productRepository.saveAndFlush(product));
	}

	@Transactional
	public ProductResponse adjustStock(Long id, AdjustProductStockRequest request) {
		int updatedRows = productRepository.adjustStockAtomically(
				id,
				request.delta(),
				MIN_STOCK_DELTA,
				MAX_STOCK_QUANTITY);

		if (updatedRows == 0) {
			if (!productRepository.existsByIdAndDeletedFalse(id)) {
				throw new ProductNotFoundException();
			}
			throw new StockUpdateRejectedException();
		}

		return ProductResponse.from(findActiveProduct(id));
	}

	@Transactional
	public void deleteProduct(Long id) {
		Product product = findActiveProduct(id);
		product.softDelete(Instant.now());
		productRepository.flush();
	}

	private Product findActiveProduct(Long id) {
		return productRepository.findByIdAndDeletedFalse(id)
				.orElseThrow(ProductNotFoundException::new);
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

}
