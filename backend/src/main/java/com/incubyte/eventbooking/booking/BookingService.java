package com.incubyte.eventbooking.booking;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;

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
		Event event = events.findById(eventId)
			.orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND, "No event with id " + eventId + "."));
		if (tickets > event.seatsAvailable()) {
			throw new ApiException(ErrorCode.INSUFFICIENT_SEATS,
					"Only " + event.seatsAvailable() + " seats are available for this event.", "tickets");
		}
		events.updateSeats(eventId, event.seatsAvailable() - tickets, now);
		BigDecimal unitPrice = event.ticketPrice();
		return bookings.insertConfirmed(userId, event, tickets, unitPrice,
				unitPrice.multiply(BigDecimal.valueOf(tickets)), now);
	}

}
