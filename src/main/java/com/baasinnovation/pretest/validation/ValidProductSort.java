package com.baasinnovation.pretest.validation;

import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

// 自定義validation 呼叫ProductSortValidator驗證
@Documented
@Constraint(validatedBy = ProductSortValidator.class)
@Target(PARAMETER)
@Retention(RUNTIME)
public @interface ValidProductSort {

	String message() default "must be a valid product sort";

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};

}
