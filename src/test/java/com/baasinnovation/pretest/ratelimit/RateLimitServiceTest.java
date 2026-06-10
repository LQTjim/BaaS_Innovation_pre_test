package com.baasinnovation.pretest.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

class RateLimitServiceTest {

	@Test
	void sameKeyShouldBeLimitedAfterCapacityIsConsumed() {
		FakeTimeProvider timeProvider = new FakeTimeProvider();
		RateLimitService rateLimitService = new RateLimitService(100, Duration.ofMinutes(10), timeProvider);
		RateLimitKey key = new RateLimitKey("user:admin", EndpointGroup.ORDER_WRITE);

		for (int i = 0; i < 20; i++) {
			assertThat(rateLimitService.tryConsume(key, EndpointGroup.ORDER_WRITE)).isTrue();
		}

		assertThat(rateLimitService.tryConsume(key, EndpointGroup.ORDER_WRITE)).isFalse();
	}

	@Test
	void differentKeysShouldNotShareBucket() {
		FakeTimeProvider timeProvider = new FakeTimeProvider();
		RateLimitService rateLimitService = new RateLimitService(100, Duration.ofMinutes(10), timeProvider);
		RateLimitKey firstKey = new RateLimitKey("user:admin", EndpointGroup.ORDER_WRITE);
		RateLimitKey secondKey = new RateLimitKey("user:user", EndpointGroup.ORDER_WRITE);

		for (int i = 0; i < 20; i++) {
			assertThat(rateLimitService.tryConsume(firstKey, EndpointGroup.ORDER_WRITE)).isTrue();
		}

		assertThat(rateLimitService.tryConsume(firstKey, EndpointGroup.ORDER_WRITE)).isFalse();
		assertThat(rateLimitService.tryConsume(secondKey, EndpointGroup.ORDER_WRITE)).isTrue();
	}

	@Test
	void differentEndpointGroupsShouldNotShareBucket() {
		FakeTimeProvider timeProvider = new FakeTimeProvider();
		RateLimitService rateLimitService = new RateLimitService(100, Duration.ofMinutes(10), timeProvider);
		RateLimitKey orderKey = new RateLimitKey("user:admin", EndpointGroup.ORDER_WRITE);
		RateLimitKey auditKey = new RateLimitKey("user:admin", EndpointGroup.AUDIT_READ);

		for (int i = 0; i < 20; i++) {
			assertThat(rateLimitService.tryConsume(orderKey, EndpointGroup.ORDER_WRITE)).isTrue();
		}

		assertThat(rateLimitService.tryConsume(orderKey, EndpointGroup.ORDER_WRITE)).isFalse();
		assertThat(rateLimitService.tryConsume(auditKey, EndpointGroup.AUDIT_READ)).isTrue();
	}

	@Test
	void bucketShouldRefillWhenTimeAdvances() {
		FakeTimeProvider timeProvider = new FakeTimeProvider();
		RateLimitService rateLimitService = new RateLimitService(100, Duration.ofMinutes(10), timeProvider);
		RateLimitKey key = new RateLimitKey("ip:127.0.0.1", EndpointGroup.AUTH_LOGIN);

		for (int i = 0; i < 5; i++) {
			assertThat(rateLimitService.tryConsume(key, EndpointGroup.AUTH_LOGIN)).isTrue();
		}
		assertThat(rateLimitService.tryConsume(key, EndpointGroup.AUTH_LOGIN)).isFalse();

		timeProvider.advance(Duration.ofSeconds(60));

		assertThat(rateLimitService.tryConsume(key, EndpointGroup.AUTH_LOGIN)).isTrue();
	}

	@Test
	void expiredBucketShouldBeRemovedAndCanBeCreatedAgain() {
		FakeTimeProvider timeProvider = new FakeTimeProvider();
		RateLimitService rateLimitService = new RateLimitService(100, Duration.ofMinutes(10), timeProvider);
		RateLimitKey key = new RateLimitKey("ip:127.0.0.1", EndpointGroup.AUTH_LOGIN);

		assertThat(rateLimitService.tryConsume(key, EndpointGroup.AUTH_LOGIN)).isTrue();
		assertThat(rateLimitService.bucketCount()).isEqualTo(1);

		timeProvider.advance(Duration.ofMinutes(11));

		assertThat(rateLimitService.bucketCount()).isZero();
		assertThat(rateLimitService.tryConsume(key, EndpointGroup.AUTH_LOGIN)).isTrue();
		assertThat(rateLimitService.bucketCount()).isEqualTo(1);
	}

	@Test
	void unknownKeyShouldFailClosedWhenCacheIsFull() {
		FakeTimeProvider timeProvider = new FakeTimeProvider();
		RateLimitService rateLimitService = new RateLimitService(1, Duration.ofMinutes(10), timeProvider);
		RateLimitKey existingKey = new RateLimitKey("user:admin", EndpointGroup.ORDER_WRITE);
		RateLimitKey unknownKey = new RateLimitKey("user:user", EndpointGroup.ORDER_WRITE);

		assertThat(rateLimitService.tryConsume(existingKey, EndpointGroup.ORDER_WRITE)).isTrue();
		assertThat(rateLimitService.tryConsume(unknownKey, EndpointGroup.ORDER_WRITE)).isFalse();
		assertThat(rateLimitService.bucketCount()).isEqualTo(1);
	}

	@Test
	void concurrentUnknownKeysShouldNotBypassMaximumSizeGuard() throws Exception {
		FakeTimeProvider timeProvider = new FakeTimeProvider();
		RateLimitService rateLimitService = new RateLimitService(1, Duration.ofMinutes(10), timeProvider);
		ExecutorService executorService = Executors.newFixedThreadPool(8);
		CountDownLatch ready = new CountDownLatch(8);
		CountDownLatch start = new CountDownLatch(1);
		List<Future<Boolean>> futures = new ArrayList<>();

		try {
			IntStream.range(0, 8)
					.forEach(index -> futures.add(executorService.submit(() -> {
						ready.countDown();
						start.await();
						return rateLimitService.tryConsume(
								new RateLimitKey("user:" + index, EndpointGroup.ORDER_WRITE),
								EndpointGroup.ORDER_WRITE);
					})));

			assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
			start.countDown();

			List<Boolean> results = new ArrayList<>();
			for (Future<Boolean> future : futures) {
				results.add(future.get(5, TimeUnit.SECONDS));
			}

			assertThat(results).filteredOn(Boolean.TRUE::equals).hasSize(1);
			assertThat(results).filteredOn(Boolean.FALSE::equals).hasSize(7);
			assertThat(rateLimitService.bucketCount()).isEqualTo(1);
		}
		finally {
			executorService.shutdownNow();
		}
	}

	private static class FakeTimeProvider implements RateLimitTimeProvider {

		private final AtomicLong nowNanos = new AtomicLong();

		@Override
		public long nanoTime() {
			return nowNanos.get();
		}

		private void advance(Duration duration) {
			nowNanos.addAndGet(duration.toNanos());
		}

	}

}
