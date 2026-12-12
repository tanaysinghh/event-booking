package com.incubyte.eventbooking.booking;

import java.math.BigDecimal;
import java.time.Instant;

import com.incubyte.eventbooking.event.Event;

/** A booking with the event it belongs to; the price fields are a snapshot taken at booking time (B5). */
public record Booking(long id, long userId, Event event, int tickets, BigDecimal unitPrice, BigDecimal totalPrice,
		BookingStatus status, Instant bookedAt, Instant cancelledAt) {
}
