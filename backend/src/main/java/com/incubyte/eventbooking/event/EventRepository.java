package com.incubyte.eventbooking.event;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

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

	static OffsetDateTime utc(Instant instant) {
		return instant.atOffset(ZoneOffset.UTC);
	}

	static Event map(ResultSet rs, int row) throws SQLException {
		return new Event(rs.getLong("id"), rs.getString("code"), rs.getString("name"), rs.getString("venue"),
				Category.valueOf(rs.getString("category")), rs.getObject("starts_at", OffsetDateTime.class).toInstant(),
				rs.getBigDecimal("ticket_price"), rs.getInt("seats_available"));
	}

}
