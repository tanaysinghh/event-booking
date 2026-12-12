package com.incubyte.eventbooking.booking;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.incubyte.eventbooking.event.Event;

@Repository
public class BookingRepository {

	private final JdbcClient jdbc;

	public BookingRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public Booking insertConfirmed(long userId, Event event, int tickets, BigDecimal unitPrice, BigDecimal totalPrice,
			Instant bookedAt) {
		long id = jdbc.sql("""
				INSERT INTO bookings (user_id, event_id, tickets, unit_price, total_price, status, booked_at)
				VALUES (:userId, :eventId, :tickets, :unitPrice, :totalPrice, 'CONFIRMED', :bookedAt)
				RETURNING id""")
			.param("userId", userId)
			.param("eventId", event.id())
			.param("tickets", tickets)
			.param("unitPrice", unitPrice)
			.param("totalPrice", totalPrice)
			.param("bookedAt", bookedAt.atOffset(ZoneOffset.UTC))
			.query(Long.class)
			.single();
		return new Booking(id, userId, event, tickets, unitPrice, totalPrice, BookingStatus.CONFIRMED, bookedAt, null);
	}

}
