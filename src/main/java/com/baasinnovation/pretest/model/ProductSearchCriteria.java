package com.baasinnovation.pretest.model;

import java.math.BigDecimal;

public record ProductSearchCriteria(
		String keyword,
		BigDecimal minPrice,
		BigDecimal maxPrice,
		boolean inStockOnly,
		ProductSort sort,
		int page,
		int size) {

	public ProductSearchCriteria(String keyword,
			BigDecimal minPrice,
			BigDecimal maxPrice,
			boolean inStockOnly,
			String sort,
			int page,
			int size) {
		this(
				keyword,
				minPrice,
				maxPrice,
				inStockOnly,
				ProductSort.fromApiValue(sort),
				page,
				size);
	}

	public ProductSearchCriteria {
		keyword = normalizeKeyword(keyword);
		if (sort == null) {
			sort = ProductSort.CREATED_DESC;
		}
	}

	public boolean hasKeyword() {
		return keyword != null;
	}

	private static String normalizeKeyword(String keyword) {
		if (keyword == null) {
			return null;
		}

		String trimmed = keyword.trim();
		if (trimmed.isEmpty()) {
			return null;
		}
		return trimmed;
	}

}
