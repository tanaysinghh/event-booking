package com.incubyte.eventbooking.event;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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

	/** Upcoming events matching the criteria; "upcoming" means starting strictly after now (D-08). */
	public List<Event> search(SearchCriteria criteria, Instant now, int limit, long offset) {
		Filter filter = Filter.of(criteria, now);
		return jdbc.sql("SELECT * FROM events WHERE " + filter.where() + " ORDER BY starts_at, id LIMIT :limit OFFSET :offset")
			.params(filter.params())
			.param("limit", limit)
			.param("offset", offset)
			.query(EventRepository::map)
			.list();
	}

	public long countSearch(SearchCriteria criteria, Instant now) {
		Filter filter = Filter.of(criteria, now);
		return jdbc.sql("SELECT count(*) FROM events WHERE " + filter.where())
			.params(filter.params())
			.query(Long.class)
			.single();
	}

	/**
	 * Builds the WHERE clause from fixed SQL fragments only; user input travels as bind parameters, never as SQL.
	 * Absent filters are left out, so they match everything (E5).
	 */
	private record Filter(String where, Map<String, Object> params) {

		static Filter of(SearchCriteria c, Instant now) {
			List<String> conditions = new ArrayList<>(List.of("deleted_at IS NULL", "starts_at > :now"));
			Map<String, Object> params = new HashMap<>(Map.of("now", utc(now)));
			if (c.name() != null) {
				conditions.add("name ILIKE :name ESCAPE '\\'");
				params.put("name", contains(c.name()));
			}
			if (c.venue() != null) {
				conditions.add("venue ILIKE :venue ESCAPE '\\'");
				params.put("venue", contains(c.venue()));
			}
			if (c.category() != null) {
				conditions.add("category = :category");
				params.put("category", c.category().name());
			}
			if (c.from() != null) {
				conditions.add("starts_at >= :from");
				params.put("from", utc(c.from()));
			}
			if (c.to() != null) {
				conditions.add("starts_at <= :to");
				params.put("to", utc(c.to()));
			}
			if (c.minPrice() != null) {
				conditions.add("ticket_price >= :minPrice");
				params.put("minPrice", c.minPrice());
			}
			if (c.maxPrice() != null) {
				conditions.add("ticket_price <= :maxPrice");
				params.put("maxPrice", c.maxPrice());
			}
			return new Filter(String.join(" AND ", conditions), params);
		}

		/** A "contains" pattern in which the user's % and _ are literal characters, not wildcards. */
		private static String contains(String text) {
			String escaped = text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
			return "%" + escaped + "%";
		}

	}

	/** Writes the editable fields only; seats_available is deliberately absent so an edit never overwrites it. */
	public Optional<Event> update(long id, EventDetails details, Instant now) {
		return jdbc.sql("""
				UPDATE events
				SET code = :code, name = :name, venue = :venue, category = :category, starts_at = :startsAt,
				    ticket_price = :price, updated_at = :now
				WHERE id = :id AND deleted_at IS NULL
				RETURNING *""")
			.param("code", details.code())
			.param("name", details.name())
			.param("venue", details.venue())
			.param("category", details.category().name())
			.param("startsAt", utc(details.startsAt()))
			.param("price", details.ticketPrice())
			.param("now", utc(now))
			.param("id", id)
			.query(EventRepository::map)
			.optional();
	}

	/**
	 * Reads the event and holds its row lock until the transaction ends. Bookings and cancellations update the same
	 * row, so they wait, and a check made under this lock stays true until commit (D-06).
	 */
	public Optional<Event> lockById(long id) {
		return jdbc.sql("SELECT * FROM events WHERE id = :id AND deleted_at IS NULL FOR UPDATE")
			.param("id", id)
			.query(EventRepository::map)
			.optional();
	}

	/** Tickets held by confirmed bookings: seats that a cancellation would hand back. */
	public long confirmedTickets(long eventId) {
		return jdbc.sql("SELECT coalesce(sum(tickets), 0) FROM bookings WHERE event_id = :id AND status = 'CONFIRMED'")
			.param("id", eventId)
			.query(Long.class)
			.single();
	}

	/** A relative update, so it adds to whatever concurrent bookings left rather than overwriting it. */
	public Event addSeats(long id, int seats, Instant now) {
		return jdbc.sql("""
				UPDATE events SET seats_available = seats_available + :seats, updated_at = :now
				WHERE id = :id
				RETURNING *""")
			.param("seats", seats)
			.param("now", utc(now))
			.param("id", id)
			.query(EventRepository::map)
			.single();
	}

	/** Relative, like every seat change, so it never overwrites what a concurrent booking did. */
	public void returnSeats(long id, int seats, Instant now) {
		jdbc.sql("UPDATE events SET seats_available = seats_available + :seats, updated_at = :now WHERE id = :id")
			.param("seats", seats)
			.param("now", utc(now))
			.param("id", id)
			.update();
	}

	public void softDelete(long id, Instant now) {
		jdbc.sql("UPDATE events SET deleted_at = :now, updated_at = :now WHERE id = :id")
			.param("now", utc(now))
			.param("id", id)
			.update();
	}

	/** Deleted events are invisible to every lookup, so they behave exactly like missing ones (E9). */
	public Optional<Event> findById(long id) {
		return jdbc.sql("SELECT * FROM events WHERE id = :id AND deleted_at IS NULL")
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
				WHERE id = :id AND deleted_at IS NULL AND seats_available >= :tickets AND starts_at > :now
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
