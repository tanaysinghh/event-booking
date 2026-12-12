package com.incubyte.eventbooking.event.dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.incubyte.eventbooking.event.Category;
import com.incubyte.eventbooking.event.Event;

public record EventResponse(long id, String code, String name, String venue, Category category, Instant startsAt,
		BigDecimal ticketPrice, int seatsAvailable) {

	public static EventResponse from(Event event) {
		return new EventResponse(event.id(), event.code(), event.name(), event.venue(), event.category(),
				event.startsAt(), event.ticketPrice(), event.seatsAvailable());
	}

}
