package com.baasinnovation.pretest.ratelimit;

import java.time.Duration;

public enum EndpointGroup {

	AUTH_LOGIN(5, 5, Duration.ofSeconds(60)),
	PRODUCT_READ(120, 60, Duration.ofSeconds(60)),
	PRODUCT_ADMIN_WRITE(30, 30, Duration.ofSeconds(60)),
	ORDER_WRITE(20, 20, Duration.ofSeconds(60)),
	AUDIT_READ(60, 30, Duration.ofSeconds(60)),
	DEFAULT_API(60, 60, Duration.ofSeconds(60));

	private final TokenBucketConfig bucketConfig;

	EndpointGroup(int capacity, int refillTokens, Duration refillPeriod) {
		this.bucketConfig = new TokenBucketConfig(capacity, refillTokens, refillPeriod);
	}

	public TokenBucketConfig bucketConfig() {
		return bucketConfig;
	}

}
