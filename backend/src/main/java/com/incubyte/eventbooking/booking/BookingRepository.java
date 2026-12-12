package com.incubyte.eventbooking.booking;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.incubyte.eventbooking.event.Category;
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

	public Optional<Booking> findById(long id) {
		return jdbc.sql(SELECT_WITH_EVENT + " WHERE b.id = :id")
			.param("id", id)
			.query(BookingRepository::map)
			.optional();
	}

	/**
	 * Flips CONFIRMED to CANCELLED in one statement and reports whether this call did it. A concurrent cancel waits
	 * on the row lock, re-checks status = 'CONFIRMED', finds it false and changes nothing (B13, D-06).
	 */
	public boolean markCancelled(long id, Instant now) {
		return jdbc.sql("UPDATE bookings SET status = 'CANCELLED', cancelled_at = :now WHERE id = :id AND status = 'CONFIRMED'")
			.param("now", now.atOffset(ZoneOffset.UTC))
			.param("id", id)
			.update() == 1;
	}

	/** Includes cancelled bookings and bookings whose event was later deleted: they are the user's history (B8). */
	public List<Booking> findByUser(long userId) {
		return jdbc.sql(SELECT_WITH_EVENT + " WHERE b.user_id = :userId ORDER BY b.booked_at DESC, b.id DESC")
			.param("userId", userId)
			.query(BookingRepository::map)
			.list();
	}

	private static final String SELECT_WITH_EVENT = """
			SELECT b.id, b.user_id, b.tickets, b.unit_price, b.total_price, b.status, b.booked_at, b.cancelled_at,
			       e.id AS event_id, e.code, e.name, e.venue, e.category, e.starts_at, e.ticket_price, e.seats_available
			FROM bookings b JOIN events e ON e.id = b.event_id""";

	private static Booking map(ResultSet rs, int row) throws SQLException {
		Event event = new Event(rs.getLong("event_id"), rs.getString("code"), rs.getString("name"),
				rs.getString("venue"), Category.valueOf(rs.getString("category")), instant(rs, "starts_at"),
				rs.getBigDecimal("ticket_price"), rs.getInt("seats_available"));
		return new Booking(rs.getLong("id"), rs.getLong("user_id"), event, rs.getInt("tickets"),
				rs.getBigDecimal("unit_price"), rs.getBigDecimal("total_price"),
				BookingStatus.valueOf(rs.getString("status")), instant(rs, "booked_at"), instant(rs, "cancelled_at"));
	}

	private static Instant instant(ResultSet rs, String column) throws SQLException {
		OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
		return value == null ? null : value.toInstant();
	}

}
