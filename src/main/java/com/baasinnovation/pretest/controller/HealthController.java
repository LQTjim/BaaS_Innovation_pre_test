package com.baasinnovation.pretest.controller;

import com.baasinnovation.pretest.dto.HealthResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Health", description = "確認服務是否正常運作")
@RestController
@RequestMapping("/api")
public class HealthController {

	@Operation(summary = "確認服務是否正常運作")
	@GetMapping("/health")
	public HealthResponse health() {
		return new HealthResponse("ok");
	}

}
