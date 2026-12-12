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

	@Transactional
	public Booking cancel(long userId, long bookingId) {
		Instant now = clock.instant();
		Booking booking = bookings.findById(bookingId)
			.orElseThrow(() -> new ApiException(ErrorCode.BOOKING_NOT_FOUND, "No booking with id " + bookingId + "."));
		// Only the person who booked may cancel, admins included (B10).
		if (booking.userId() != userId) {
			throw new ApiException(ErrorCode.NOT_BOOKING_OWNER, "Only the person who made this booking can cancel it.");
		}
		if (booking.status() == BookingStatus.CANCELLED) {
			throw alreadyCancelled();
		}
		if (!booking.event().startsAt().isAfter(now)) {
			throw new ApiException(ErrorCode.EVENT_ALREADY_STARTED, "This event has already started.");
		}
		// The status check above only gives a good message; this conditional update decides who actually cancels.
		if (!bookings.markCancelled(bookingId, now)) {
			throw alreadyCancelled();
		}
		events.returnSeats(booking.event().id(), booking.tickets(), now);
		return new Booking(booking.id(), booking.userId(), booking.event(), booking.tickets(), booking.unitPrice(),
				booking.totalPrice(), BookingStatus.CANCELLED, booking.bookedAt(), now);
	}

	public List<Booking> bookingsOf(long userId) {
		return bookings.findByUser(userId);
	}

	private static ApiException alreadyCancelled() {
		return new ApiException(ErrorCode.BOOKING_ALREADY_CANCELLED, "This booking is already cancelled.");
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
