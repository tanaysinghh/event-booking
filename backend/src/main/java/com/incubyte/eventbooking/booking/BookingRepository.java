package com.incubyte.eventbooking.booking;

import java.math.BigDecimal;
import java.time.Instant;

import org.springframework.stereotype.Repository;

import com.incubyte.eventbooking.event.Event;

@Repository
public class BookingRepository {

	public Booking insertConfirmed(long userId, Event event, int tickets, BigDecimal unitPrice, BigDecimal totalPrice,
			Instant bookedAt) {
		throw new UnsupportedOperationException("not implemented yet");
	}

}
