package com.incubyte.eventbooking.event;

import java.math.BigDecimal;
import java.time.Instant;

/** The fields an admin edits. Seats are not among them: they change only by relative updates (D-12). */
public record EventDetails(String code, String name, String venue, Category category, Instant startsAt,
		BigDecimal ticketPrice) {
}
