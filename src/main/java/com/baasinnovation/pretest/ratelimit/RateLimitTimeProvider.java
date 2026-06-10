package com.baasinnovation.pretest.ratelimit;

@FunctionalInterface
public interface RateLimitTimeProvider {

	long nanoTime();

}
