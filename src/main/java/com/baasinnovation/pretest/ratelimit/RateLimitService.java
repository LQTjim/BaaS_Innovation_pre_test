package com.baasinnovation.pretest.ratelimit;

import java.time.Duration;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Service;

@Service
public class RateLimitService {

	private static final long DEFAULT_MAXIMUM_SIZE = 10_000;

	private static final Duration DEFAULT_EXPIRE_AFTER_ACCESS = Duration.ofMinutes(10);

	private final Cache<RateLimitKey, TokenBucket> buckets;

	private final RateLimitTimeProvider timeProvider;

	private final long maximumSize;

	private final Object bucketCreationLock = new Object();

	public RateLimitService() {
		this(DEFAULT_MAXIMUM_SIZE, DEFAULT_EXPIRE_AFTER_ACCESS, System::nanoTime);
	}

	RateLimitService(long maximumSize, Duration expireAfterAccess, RateLimitTimeProvider timeProvider) {
		this.maximumSize = maximumSize;
		this.timeProvider = timeProvider;
		this.buckets = Caffeine.newBuilder()
				.maximumSize(maximumSize)
				.expireAfterAccess(expireAfterAccess)
				.ticker(timeProvider::nanoTime)
				.build();
	}

	public boolean tryConsume(RateLimitKey key, EndpointGroup endpointGroup) {
		TokenBucket bucket = buckets.getIfPresent(key);
		if (bucket == null) {
			bucket = getOrCreateBucket(key, endpointGroup);
			if (bucket == null) {
				return false;
			}
		}

		return bucket.tryConsume(timeProvider.nanoTime());
	}

	public void clear() {
		buckets.invalidateAll();
		buckets.cleanUp();
	}

	long bucketCount() {
		buckets.cleanUp();
		return buckets.estimatedSize();
	}

	private TokenBucket getOrCreateBucket(RateLimitKey key, EndpointGroup endpointGroup) {
		synchronized (bucketCreationLock) {
			buckets.cleanUp();

			TokenBucket bucket = buckets.getIfPresent(key);
			if (bucket != null) {
				return bucket;
			}
			if (buckets.estimatedSize() >= maximumSize) {
				return null;
			}

			TokenBucket createdBucket = new TokenBucket(endpointGroup.bucketConfig(), timeProvider.nanoTime());
			buckets.put(key, createdBucket);
			return createdBucket;
		}
	}

}
