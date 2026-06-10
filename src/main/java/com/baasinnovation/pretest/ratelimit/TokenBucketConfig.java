package com.baasinnovation.pretest.ratelimit;

import java.time.Duration;

public record TokenBucketConfig(
		int capacity,
		int refillTokens,
		Duration refillPeriod) {
}
