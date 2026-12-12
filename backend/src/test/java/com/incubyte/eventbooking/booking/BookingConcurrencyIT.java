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

/** Many people racing for the last seats: never oversell, and the totals must add up (B6, B7). */
class BookingConcurrencyIT extends ApiIT {

	private static final int SEATS = 5;

	private static final int BUYERS = 20;

	@RepeatedTest(5)
	void concurrentBookingsForTheLastSeatsNeverOversell() throws Exception {
		long eventId = createEvent(adminToken(), "LASTSEATS", "2026-12-20T10:00:00Z", "500.00", SEATS);
		List<String> tokens = new ArrayList<>();
		for (int i = 0; i < BUYERS; i++) {
			tokens.add(userToken("buyer" + i + "@example.com"));
		}

		ExecutorService pool = Executors.newFixedThreadPool(BUYERS);
		CountDownLatch start = new CountDownLatch(1);
		List<Future<Integer>> statuses = new ArrayList<>();
		for (String token : tokens) {
			statuses.add(pool.submit(() -> {
				start.await(); // release every request at the same moment
				return http.post().uri("/api/events/{id}/book", eventId)
					.header(HttpHeaders.AUTHORIZATION, bearer(token))
					.contentType(APPLICATION_JSON).body(Map.of("tickets", 1))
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
		assertThat(countByStatus).containsExactlyInAnyOrderEntriesOf(Map.of(201, (long) SEATS, 409, (long) (BUYERS - SEATS)));
		assertThat(seatsOf(eventId)).isZero();
		assertThat(jdbc.sql("SELECT coalesce(sum(tickets), 0) FROM bookings WHERE event_id = :id").param("id", eventId)
			.query(Integer.class).single()).isEqualTo(SEATS);
	}

}
