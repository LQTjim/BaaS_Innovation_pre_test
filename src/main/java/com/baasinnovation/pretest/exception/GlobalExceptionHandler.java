package com.baasinnovation.pretest.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import jakarta.validation.ConstraintViolationException;

import com.baasinnovation.pretest.dto.ApiErrorResponse;

@RestControllerAdvice
public class GlobalExceptionHandler {

	@ExceptionHandler(InvalidCredentialsException.class)
	public ResponseEntity<ApiErrorResponse> handleInvalidCredentials() {
		return buildErrorResponse(HttpStatus.UNAUTHORIZED, "AUTH_INVALID_CREDENTIALS", "帳號或密碼不正確");
	}

	@ExceptionHandler({
			MethodArgumentNotValidException.class,
			ConstraintViolationException.class,
			HandlerMethodValidationException.class,
			MethodArgumentTypeMismatchException.class,
			InvalidRequestException.class
	})
	public ResponseEntity<ApiErrorResponse> handleValidationFailure() {
		return buildErrorResponse(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "請確認輸入資料是否正確");
	}

	@ExceptionHandler(ProductNotFoundException.class)
	public ResponseEntity<ApiErrorResponse> handleProductNotFound() {
		return buildErrorResponse(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND", "商品不存在");
	}

	@ExceptionHandler(StockUpdateRejectedException.class)
	public ResponseEntity<ApiErrorResponse> handleStockUpdateRejected() {
		return buildErrorResponse(HttpStatus.CONFLICT, "STOCK_UPDATE_REJECTED", "庫存調整失敗");
	}

	@ExceptionHandler(InsufficientStockException.class)
	public ResponseEntity<ApiErrorResponse> handleInsufficientStock() {
		return buildErrorResponse(HttpStatus.CONFLICT, "INSUFFICIENT_STOCK", "庫存不足");
	}

	private ResponseEntity<ApiErrorResponse> buildErrorResponse(HttpStatus status, String code, String message) {
		return ResponseEntity.status(status)
				.body(new ApiErrorResponse(code, message));
	}

}
