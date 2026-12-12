package com.incubyte.eventbooking.event;

import java.time.Clock;
import java.time.Instant;

import org.springframework.stereotype.Service;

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
		return events.insert(details, seatsAvailable, clock.instant());
	}

	public PageResponse<Event> listUpcoming(int page, int size) {
		Instant now = clock.instant();
		return PageResponse.of(events.findUpcoming(now, size, (long) page * size), page, size,
				events.countUpcoming(now));
	}

}
