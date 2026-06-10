package com.baasinnovation.pretest.support;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.PostgreSQLContainer;

import com.baasinnovation.pretest.ratelimit.RateLimitService;

public abstract class PostgresIntegrationTest {

	@ServiceConnection
	static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine");

	@Autowired
	private RateLimitService rateLimitService;

	static {
		POSTGRES.start();
	}

	@BeforeEach
	void resetRateLimiter() {
		rateLimitService.clear();
	}

}
