package com.incubyte.eventbooking.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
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

import com.incubyte.eventbooking.common.ApiException;
import com.incubyte.eventbooking.common.ErrorCode;
import com.incubyte.eventbooking.event.Category;
import com.incubyte.eventbooking.event.Event;
import com.incubyte.eventbooking.event.EventRepository;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

	private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

	@Mock
	private EventRepository events;

	@Mock
	private BookingRepository bookings;

	private BookingService service;

	@BeforeEach
	void setUp() {
		service = new BookingService(events, bookings, Clock.fixed(NOW, ZoneOffset.UTC));
		// The repository returns what it was asked to store, so the test sees the service's own numbers.
		lenient().when(bookings.insertConfirmed(anyLong(), any(), anyInt(), any(), any(), any()))
			.thenAnswer(call -> new Booking(1, call.getArgument(0), call.getArgument(1), call.getArgument(2),
					call.getArgument(3), call.getArgument(4), BookingStatus.CONFIRMED, call.getArgument(5), null));
	}

	@Test
	void totalIsTheCurrentTicketPriceTimesTheNumberOfTickets() {
		when(events.reserveSeats(7, 3, NOW)).thenReturn(Optional.of(event(7, "1499.50", 117)));

		Booking booking = service.book(42, 7, 3);

		assertThat(booking.unitPrice()).isEqualByComparingTo("1499.50");
		assertThat(booking.totalPrice()).isEqualByComparingTo("4498.50");
		assertThat(booking.bookedAt()).isEqualTo(NOW);
		assertThat(booking.userId()).isEqualTo(42);
	}

	@Test
	void bookingMoreTicketsThanSeatsLeftIsRejectedAndNothingIsWritten() {
		when(events.findById(7)).thenReturn(Optional.of(event(7, "100.00", 3)));

		assertThatThrownBy(() -> service.book(42, 7, 4))
			.isInstanceOfSatisfying(ApiException.class,
					e -> assertThat(e.code()).isEqualTo(ErrorCode.INSUFFICIENT_SEATS));
		verify(bookings, never()).insertConfirmed(anyLong(), any(), anyInt(), any(), any(), any());
	}

	@Test
	void bookingAnEventThatStartsExactlyNowIsRejectedAsAlreadyStarted() {
		Event startingNow = new Event(7, "CODE-7", "Event", "Venue", Category.CONCERT, NOW, new BigDecimal("100.00"), 50);
		when(events.findById(7)).thenReturn(Optional.of(startingNow));

		assertThatThrownBy(() -> service.book(42, 7, 1))
			.isInstanceOfSatisfying(ApiException.class,
					e -> assertThat(e.code()).isEqualTo(ErrorCode.EVENT_ALREADY_STARTED));
		verify(bookings, never()).insertConfirmed(anyLong(), any(), anyInt(), any(), any(), any());
	}

	@Test
	void bookingAnUnknownEventIsRejectedAsNotFound() {
		when(events.findById(7)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.book(42, 7, 1))
			.isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.code()).isEqualTo(ErrorCode.EVENT_NOT_FOUND));
	}

	static Event event(long id, String price, int seats) {
		return new Event(id, "CODE-" + id, "Event", "Venue", Category.CONCERT, NOW.plusSeconds(86_400),
				new BigDecimal(price), seats);
	}

}
