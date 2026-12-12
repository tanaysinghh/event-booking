package com.incubyte.eventbooking.event;

import java.time.Clock;
import java.time.Instant;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.incubyte.eventbooking.common.ApiException;
import com.incubyte.eventbooking.common.ErrorCode;
import com.incubyte.eventbooking.common.PageResponse;

@Service
public class EventService {

	static final int SEAT_CAP = 1_000_000;

	private final EventRepository events;

	private final Clock clock;

	public EventService(EventRepository events, Clock clock) {
		this.events = events;
		this.clock = clock;
	}

	public Event create(EventDetails details, int seatsAvailable) {
		Instant now = clock.instant();
		// Checked here, not with @Future, so the application clock decides "now" (D-08).
		if (!details.startsAt().isAfter(now)) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "must be in the future", "startsAt");
		}
		try {
			return events.insert(details, seatsAvailable, now);
		}
		catch (DuplicateKeyException e) {
			// The unique index decides, so two admins racing for one code cannot both succeed (E3).
			throw codeTaken(details.code());
		}
	}

	public Event update(long id, EventDetails details) {
		Instant now = clock.instant();
		Event current = events.findById(id).orElseThrow(() -> notFound(id));
		// An unchanged start is fine even after the event began, so typos stay fixable; a new start must be ahead (E7).
		boolean startChanged = !details.startsAt().equals(current.startsAt());
		if (startChanged && !details.startsAt().isAfter(now)) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "must be in the future", "startsAt");
		}
		try {
			return events.update(id, details, now).orElseThrow(() -> notFound(id));
		}
		catch (DuplicateKeyException e) {
			throw codeTaken(details.code());
		}
	}

	/**
	 * Seats left plus seats held by confirmed bookings may not pass the cap, because a cancellation hands those back
	 * and must never break the database CHECK (E13). The row lock keeps the sum stable until commit.
	 */
	@Transactional
	public Event addSeats(long id, int seats) {
		Event event = events.lockById(id).orElseThrow(() -> notFound(id));
		long afterAdding = event.seatsAvailable() + events.confirmedTickets(id) + seats;
		if (afterAdding > SEAT_CAP) {
			throw new ApiException(ErrorCode.SEAT_LIMIT_EXCEEDED,
					"An event can have at most " + SEAT_CAP + " seats, counting booked tickets.", "seats");
		}
		return events.addSeats(id, seats, clock.instant());
	}

	/**
	 * Refused while anyone holds a confirmed booking (E12). The row lock makes a racing booking wait, so it cannot
	 * slip in between the check and the delete; once deleted, that booking finds no event and gets 404.
	 */
	@Transactional
	public void delete(long id) {
		events.lockById(id).orElseThrow(() -> notFound(id));
		if (events.confirmedTickets(id) > 0) {
			throw new ApiException(ErrorCode.EVENT_HAS_BOOKINGS,
					"This event has confirmed bookings, so it cannot be deleted.");
		}
		events.softDelete(id, clock.instant());
	}

	public PageResponse<Event> search(SearchCriteria criteria, int page, int size) {
		if (criteria.from() != null && criteria.to() != null && criteria.from().isAfter(criteria.to())) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "must not be after 'to'", "from");
		}
		if (criteria.minPrice() != null && criteria.maxPrice() != null
				&& criteria.minPrice().compareTo(criteria.maxPrice()) > 0) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "must not be above 'maxPrice'", "minPrice");
		}
		Instant now = clock.instant();
		return PageResponse.of(events.search(criteria, now, size, (long) page * size), page, size,
				events.countSearch(criteria, now));
	}

	/** The plain list is a search with no filters, so both always agree on what "upcoming" means. */
	public PageResponse<Event> listUpcoming(int page, int size) {
		return search(SearchCriteria.NONE, page, size);
	}

	private static ApiException notFound(long id) {
		return new ApiException(ErrorCode.EVENT_NOT_FOUND, "No event with id " + id + ".");
	}

	private static ApiException codeTaken(String code) {
		return new ApiException(ErrorCode.EVENT_CODE_TAKEN, "Another event already uses code " + code + ".", "code");
	}

}
