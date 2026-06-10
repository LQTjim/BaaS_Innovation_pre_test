package com.baasinnovation.pretest.ratelimit;

class TokenBucket {

	private final int capacity;

	private final int refillTokens;

	private final long refillPeriodNanos;

	private double tokens;

	private long lastRefillNanos;

	TokenBucket(TokenBucketConfig config, long createdAtNanos) {
		this.capacity = config.capacity();
		this.refillTokens = config.refillTokens();
		this.refillPeriodNanos = config.refillPeriod().toNanos();
		this.tokens = config.capacity();
		this.lastRefillNanos = createdAtNanos;
	}

	synchronized boolean tryConsume(long nowNanos) {
		refill(nowNanos);
		if (tokens < 1.0d) {
			return false;
		}

		tokens -= 1.0d;
		return true;
	}

	private void refill(long nowNanos) {
		long elapsedNanos = nowNanos - lastRefillNanos;
		if (elapsedNanos <= 0) {
			return;
		}

		double refillAmount = ((double) elapsedNanos / refillPeriodNanos) * refillTokens;
		tokens = Math.min(capacity, tokens + refillAmount);
		lastRefillNanos = nowNanos;
	}

}
