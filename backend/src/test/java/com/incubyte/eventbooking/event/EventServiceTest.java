package com.incubyte.eventbooking.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import com.incubyte.eventbooking.common.ApiException;
import com.incubyte.eventbooking.common.ErrorCode;

@ExtendWith(MockitoExtension.class)
class EventServiceTest {

	private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

	@Mock
	private EventRepository events;

	private EventService service;

	@BeforeEach
	void setUp() {
		service = new EventService(events, Clock.fixed(NOW, ZoneOffset.UTC));
	}

	@Test
	void creatingAnEventThatStartsInThePastIsRejected() {
		assertThatThrownBy(() -> service.create(details("CODE", NOW.minusSeconds(1)), 10))
			.isInstanceOfSatisfying(ApiException.class, e -> {
				assertThat(e.code()).isEqualTo(ErrorCode.VALIDATION_FAILED);
				assertThat(e.field()).isEqualTo("startsAt");
			});
		verifyNoInteractions(events);
	}

	@Test
	void creatingAnEventThatStartsExactlyNowIsRejected() {
		assertThatThrownBy(() -> service.create(details("CODE", NOW), 10)).isInstanceOf(ApiException.class);
	}

	@Test
	void aCodeTheDatabaseReportsAsDuplicateIsRejectedAsTaken() {
		when(events.insert(any(), anyInt(), any())).thenThrow(new DuplicateKeyException("events_code_uk"));

		assertThatThrownBy(() -> service.create(details("CODE", NOW.plusSeconds(60)), 10))
			.isInstanceOfSatisfying(ApiException.class,
					e -> assertThat(e.code()).isEqualTo(ErrorCode.EVENT_CODE_TAKEN));
	}

	@Test
	void searchingWithFromAfterToIsRejected() {
		var criteria = new SearchCriteria(null, null, null, NOW.plusSeconds(60), NOW, null, null);

		assertThatThrownBy(() -> service.search(criteria, 0, 20))
			.isInstanceOfSatisfying(ApiException.class, e -> {
				assertThat(e.code()).isEqualTo(ErrorCode.VALIDATION_FAILED);
				assertThat(e.field()).isEqualTo("from");
			});
		verifyNoInteractions(events);
	}

	@Test
	void searchingWithMinPriceAboveMaxPriceIsRejected() {
		var criteria = new SearchCriteria(null, null, null, null, null, new BigDecimal("900"), new BigDecimal("100"));

		assertThatThrownBy(() -> service.search(criteria, 0, 20))
			.isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.field()).isEqualTo("minPrice"));
		verifyNoInteractions(events);
	}

	@Test
	void updatingAStartedEventIsAllowedWhenItsStartIsUnchanged() {
		Instant startedAnHourAgo = NOW.minusSeconds(3600);
		when(events.findById(7)).thenReturn(Optional.of(existing(7, startedAnHourAgo)));
		when(events.update(eq(7L), any(), eq(NOW))).thenReturn(Optional.of(existing(7, startedAnHourAgo)));

		assertThat(service.update(7, details("CODE", startedAnHourAgo))).isNotNull();
	}

	@Test
	void changingTheStartToAnotherPastTimeIsRejected() {
		when(events.findById(7)).thenReturn(Optional.of(existing(7, NOW.minusSeconds(3600))));

		assertThatThrownBy(() -> service.update(7, details("CODE", NOW.minusSeconds(60))))
			.isInstanceOfSatisfying(ApiException.class, e -> {
				assertThat(e.code()).isEqualTo(ErrorCode.VALIDATION_FAILED);
				assertThat(e.field()).isEqualTo("startsAt");
			});
	}

	@Test
	void updatingAnUnknownEventIsRejectedAsNotFound() {
		when(events.findById(7)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.update(7, details("CODE", NOW.plusSeconds(60))))
			.isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.code()).isEqualTo(ErrorCode.EVENT_NOT_FOUND));
	}

	@Test
	void addingSeatsPastTheCapCountingConfirmedTicketsIsRejected() {
		when(events.lockById(7)).thenReturn(Optional.of(withSeats(7, 998_000)));
		when(events.confirmedTickets(7)).thenReturn(1_000L);

		assertThatThrownBy(() -> service.addSeats(7, 2_000))
			.isInstanceOfSatisfying(ApiException.class,
					e -> assertThat(e.code()).isEqualTo(ErrorCode.SEAT_LIMIT_EXCEEDED));
	}

	@Test
	void addingSeatsUpToTheCapIsAllowed() {
		when(events.lockById(7)).thenReturn(Optional.of(withSeats(7, 998_000)));
		when(events.confirmedTickets(7)).thenReturn(1_000L);
		when(events.addSeats(7, 1_000, NOW)).thenReturn(withSeats(7, 999_000));

		assertThat(service.addSeats(7, 1_000).seatsAvailable()).isEqualTo(999_000);
	}

	@Test
	void deletingAnEventWithConfirmedBookingsIsRefused() {
		when(events.lockById(7)).thenReturn(Optional.of(withSeats(7, 10)));
		when(events.confirmedTickets(7)).thenReturn(2L);

		assertThatThrownBy(() -> service.delete(7))
			.isInstanceOfSatisfying(ApiException.class,
					e -> assertThat(e.code()).isEqualTo(ErrorCode.EVENT_HAS_BOOKINGS));
		verify(events, never()).softDelete(anyLong(), any());
	}

	@Test
	void deletingAnEventWithoutConfirmedBookingsMarksItDeleted() {
		when(events.lockById(7)).thenReturn(Optional.of(withSeats(7, 10)));
		when(events.confirmedTickets(7)).thenReturn(0L);

		service.delete(7);

		verify(events).softDelete(7, NOW);
	}

	static Event withSeats(long id, int seats) {
		return new Event(id, "CODE", "Name", "Venue", Category.CONCERT, NOW.plusSeconds(86_400),
				new BigDecimal("10.00"), seats);
	}

	static Event existing(long id, Instant startsAt) {
		return new Event(id, "CODE", "Name", "Venue", Category.CONCERT, startsAt, new BigDecimal("100.00"), 10);
	}

	static EventDetails details(String code, Instant startsAt) {
		return new EventDetails(code, "Name", "Venue", Category.CONCERT, startsAt, new BigDecimal("100.00"));
	}

}
