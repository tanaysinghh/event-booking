package com.incubyte.eventbooking.event;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class EventRepository {

	private final JdbcClient jdbc;

	public EventRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public Event insert(EventDetails details, int seatsAvailable, Instant now) {
		return jdbc.sql("""
				INSERT INTO events (code, name, venue, category, starts_at, ticket_price, seats_available,
				                    created_at, updated_at)
				VALUES (:code, :name, :venue, :category, :startsAt, :price, :seats, :now, :now)
				RETURNING *""")
			.param("code", details.code())
			.param("name", details.name())
			.param("venue", details.venue())
			.param("category", details.category().name())
			.param("startsAt", utc(details.startsAt()))
			.param("price", details.ticketPrice())
			.param("seats", seatsAvailable)
			.param("now", utc(now))
			.query(EventRepository::map)
			.single();
	}

	/** Upcoming means it starts strictly after now; "now" comes from the application clock (D-08). */
	public List<Event> findUpcoming(Instant now, int limit, long offset) {
		return jdbc.sql("""
				SELECT * FROM events
				WHERE starts_at > :now
				ORDER BY starts_at, id
				LIMIT :limit OFFSET :offset""")
			.param("now", utc(now))
			.param("limit", limit)
			.param("offset", offset)
			.query(EventRepository::map)
			.list();
	}

	public long countUpcoming(Instant now) {
		return jdbc.sql("SELECT count(*) FROM events WHERE starts_at > :now")
			.param("now", utc(now))
			.query(Long.class)
			.single();
	}

	public Optional<Event> findById(long id) {
		return jdbc.sql("SELECT * FROM events WHERE id = :id")
			.param("id", id)
			.query(EventRepository::map)
			.optional();
	}

	/**
	 * Takes the seats only if they are still there and the event has not started, in one statement (D-06).
	 * PostgreSQL locks the row and, for a waiting transaction, re-checks the WHERE clause against the newly committed
	 * row, so two requests can never both take the last seat. Empty means nothing changed.
	 */
	public Optional<Event> reserveSeats(long id, int tickets, Instant now) {
		return jdbc.sql("""
				UPDATE events
				SET seats_available = seats_available - :tickets, updated_at = :now
				WHERE id = :id AND seats_available >= :tickets AND starts_at > :now
				RETURNING *""")
			.param("tickets", tickets)
			.param("now", utc(now))
			.param("id", id)
			.query(EventRepository::map)
			.optional();
	}

	static OffsetDateTime utc(Instant instant) {
		return instant.atOffset(ZoneOffset.UTC);
	}

	static Event map(ResultSet rs, int row) throws SQLException {
		return new Event(rs.getLong("id"), rs.getString("code"), rs.getString("name"), rs.getString("venue"),
				Category.valueOf(rs.getString("category")), rs.getObject("starts_at", OffsetDateTime.class).toInstant(),
				rs.getBigDecimal("ticket_price"), rs.getInt("seats_available"));
	}

}
