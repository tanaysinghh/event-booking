package com.incubyte.eventbooking.event;

import java.time.Clock;
import java.time.Instant;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import com.incubyte.eventbooking.common.ApiException;
import com.incubyte.eventbooking.common.ErrorCode;
import com.incubyte.eventbooking.common.PageResponse;

@Service
public class EventService {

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
			throw new ApiException(ErrorCode.EVENT_CODE_TAKEN, "Another event already uses code " + details.code() + ".",
					"code");
		}
	}

	public Event update(long id, EventDetails details) {
		throw new UnsupportedOperationException("not implemented yet");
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

}
