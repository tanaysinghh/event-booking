package com.incubyte.eventbooking.event;

import java.time.Clock;

import org.springframework.stereotype.Service;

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

}
