package com.incubyte.eventbooking.booking.dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.incubyte.eventbooking.booking.Booking;
import com.incubyte.eventbooking.booking.BookingStatus;
import com.incubyte.eventbooking.event.Event;

public record BookingResponse(long id, EventSummary event, int tickets, BigDecimal unitPrice, BigDecimal totalPrice,
		BookingStatus status, Instant bookedAt, Instant cancelledAt) {

	public static BookingResponse from(Booking booking) {
		return new BookingResponse(booking.id(), EventSummary.from(booking.event()), booking.tickets(),
				booking.unitPrice(), booking.totalPrice(), booking.status(), booking.bookedAt(), booking.cancelledAt());
	}

	/** Enough of the event for a "My Bookings" list without a second request. */
	public record EventSummary(long id, String code, String name, String venue, Instant startsAt) {

		static EventSummary from(Event event) {
			return new EventSummary(event.id(), event.code(), event.name(), event.venue(), event.startsAt());
		}

	}

}
