package com.baasinnovation.pretest.controller;

import com.baasinnovation.pretest.dto.ApiErrorResponse;
import com.baasinnovation.pretest.dto.LoginRequest;
import com.baasinnovation.pretest.dto.LoginResponse;
import com.baasinnovation.pretest.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Auth", description = "用戶認證")
@RestController
@RequestMapping("/api/auth")
public class AuthController {

	private final AuthService authService;

	public AuthController(AuthService authService) {
		this.authService = authService;
	}

	@Operation(summary = "登入並取得 JWT token")
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "登入成功",
					content = @Content(schema = @Schema(implementation = LoginResponse.class))),
			@ApiResponse(responseCode = "400", description = "Request validation failed",
					content = @Content(schema = @Schema(implementation = ApiErrorResponse.class),
							examples = @ExampleObject(value = """
									{"code":"VALIDATION_FAILED","message":"請確認輸入資料是否正確"}
									"""))),
			@ApiResponse(responseCode = "401", description = "帳號或密碼不正確",
					content = @Content(schema = @Schema(implementation = ApiErrorResponse.class),
							examples = @ExampleObject(value = """
									{"code":"AUTH_INVALID_CREDENTIALS","message":"帳號或密碼不正確"}
									""")))
	})
	@PostMapping("/login")
	public LoginResponse login(@Valid @RequestBody LoginRequest request) {
		return authService.login(request);
	}

}
