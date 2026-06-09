package com.baasinnovation.pretest.model;

import java.util.Arrays;

import com.baasinnovation.pretest.exception.InvalidRequestException;

public enum ProductSort {
	/*
	基本 enum 寫法是：
	public enum ProductSort {
		CREATED_DESC,
		CREATED_ASC,
		PRICE_DESC,
		PRICE_ASC
	}
	目前寫法是在每個 enum 常數上額外綁定 API 字串值
	*/
	CREATED_DESC("created_desc"),
	CREATED_ASC("created_asc"),
	PRICE_DESC("price_desc"),
	PRICE_ASC("price_asc");

	private final String apiValue;

	ProductSort(String apiValue) {
		this.apiValue = apiValue;
	}

	public static boolean isValidApiValue(String value) {
		if (value == null || value.isBlank()) {
			return true;
		}

		return Arrays.stream(values())
				.anyMatch(sort -> sort.apiValue.equals(value.trim()));
	}

	public static ProductSort fromApiValue(String value) {
		if (value == null || value.isBlank()) {
			return CREATED_DESC;
		}

		return Arrays.stream(values())
				.filter(sort -> sort.apiValue.equals(value.trim()))
				.findFirst()
				.orElseThrow(InvalidRequestException::new);
	}

}
