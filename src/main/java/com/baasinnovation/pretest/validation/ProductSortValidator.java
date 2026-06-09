package com.baasinnovation.pretest.validation;

import com.baasinnovation.pretest.model.ProductSort;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class ProductSortValidator implements ConstraintValidator<ValidProductSort, String> {

	@Override
	public boolean isValid(String value, ConstraintValidatorContext context) {
		return ProductSort.isValidApiValue(value);
	}

}
