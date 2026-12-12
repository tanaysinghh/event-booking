package com.incubyte.eventbooking.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.junit.jupiter.api.RepeatedTest;
import org.springframework.http.HttpHeaders;

import com.incubyte.eventbooking.support.ApiIT;

/** Simultaneous cancels of one booking: exactly one wins and the seats come back once (B13). */
class CancelConcurrencyIT extends ApiIT {

	private static final int ATTEMPTS = 8;

	@RepeatedTest(5)
	void concurrentCancellationsReturnTheSeatsExactlyOnce() throws Exception {
		long eventId = createEvent(adminToken(), "COLDPLAY", "2026-12-20T14:00:00Z", "1500.00", 10);
		String asha = userToken("asha@example.com");
		@SuppressWarnings("unchecked")
		Map<String, Object> booking = http.post().uri("/api/events/{id}/book", eventId)
			.header(HttpHeaders.AUTHORIZATION, bearer(asha)).contentType(APPLICATION_JSON).body(Map.of("tickets", 4))
			.exchange().expectStatus().isCreated()
			.expectBody(Map.class).returnResult().getResponseBody();
		long bookingId = ((Number) booking.get("id")).longValue();

		ExecutorService pool = Executors.newFixedThreadPool(ATTEMPTS);
		CountDownLatch start = new CountDownLatch(1);
		List<Future<Integer>> statuses = new ArrayList<>();
		for (int i = 0; i < ATTEMPTS; i++) {
			statuses.add(pool.submit(() -> {
				start.await(); // release every cancel at the same moment
				return http.post().uri("/api/bookings/{id}/cancel", bookingId)
					.header(HttpHeaders.AUTHORIZATION, bearer(asha))
					.exchange()
					.returnResult()
					.getStatus()
					.value();
			}));
		}
		start.countDown();
		List<Integer> results = new ArrayList<>();
		for (Future<Integer> status : statuses) {
			results.add(status.get());
		}
		pool.shutdown();

		Map<Integer, Long> countByStatus = results.stream()
			.collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
		assertThat(countByStatus).containsExactlyInAnyOrderEntriesOf(Map.of(200, 1L, 409, (long) (ATTEMPTS - 1)));
		assertThat(seatsOf(eventId)).as("4 tickets returned exactly once").isEqualTo(10);
	}

}
