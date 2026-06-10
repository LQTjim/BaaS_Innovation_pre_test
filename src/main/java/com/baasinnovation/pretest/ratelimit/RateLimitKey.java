package com.baasinnovation.pretest.ratelimit;

public record RateLimitKey(
		String identity,
		EndpointGroup endpointGroup) {
}
