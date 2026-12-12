package com.incubyte.eventbooking.booking;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.incubyte.eventbooking.common.ApiException;
import com.incubyte.eventbooking.common.ErrorCode;
import com.incubyte.eventbooking.event.Event;
import com.incubyte.eventbooking.event.EventRepository;

@Service
public class BookingService {

	private final EventRepository events;

	private final BookingRepository bookings;

	private final Clock clock;

	public BookingService(EventRepository events, BookingRepository bookings, Clock clock) {
		this.events = events;
		this.bookings = bookings;
		this.clock = clock;
	}

	/** The seat change and the booking row commit together or not at all (B6). */
	@Transactional
	public Booking book(long userId, long eventId, int tickets) {
		Instant now = clock.instant();
		// The atomic update makes the decision; reading first would let two requests take the same seat (B7).
		Event event = events.reserveSeats(eventId, tickets, now)
			.orElseThrow(() -> rejectionFor(eventId, tickets, now));
		BigDecimal unitPrice = event.ticketPrice();
		return bookings.insertConfirmed(userId, event, tickets, unitPrice,
				unitPrice.multiply(BigDecimal.valueOf(tickets)), now);
	}

	public Booking cancel(long userId, long bookingId) {
		throw new UnsupportedOperationException("not implemented yet");
	}

	public List<Booking> bookingsOf(long userId) {
		return bookings.findByUser(userId);
	}

	/** Only explains a refusal the update already made; it does not decide anything. */
	private ApiException rejectionFor(long eventId, int tickets, Instant now) {
		Event event = events.findById(eventId).orElse(null);
		if (event == null) {
			return new ApiException(ErrorCode.EVENT_NOT_FOUND, "No event with id " + eventId + ".");
		}
		// Starting exactly now counts as started; the server clock decides, not the client's (B4, D-08).
		if (!event.startsAt().isAfter(now)) {
			return new ApiException(ErrorCode.EVENT_ALREADY_STARTED, "This event has already started.");
		}
		return new ApiException(ErrorCode.INSUFFICIENT_SEATS,
				"Only " + event.seatsAvailable() + " seats are available for this event.", "tickets");
	}

}
