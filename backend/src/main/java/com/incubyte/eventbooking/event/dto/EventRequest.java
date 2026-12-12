package com.incubyte.eventbooking.event.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

import com.incubyte.eventbooking.event.Category;
import com.incubyte.eventbooking.event.EventDetails;

/** Create body. startsAt must carry an offset, so the instant is never ambiguous (D-08). */
public record EventRequest(String code, String name, String venue, Category category, OffsetDateTime startsAt,
		BigDecimal ticketPrice, Integer seatsAvailable) {

	public EventDetails details() {
		return new EventDetails(code, name, venue, category, startsAt.toInstant(), ticketPrice);
	}

}
