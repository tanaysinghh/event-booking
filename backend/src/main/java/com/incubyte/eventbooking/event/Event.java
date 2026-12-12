package com.incubyte.eventbooking.event;

import java.math.BigDecimal;
import java.time.Instant;

public record Event(long id, String code, String name, String venue, Category category, Instant startsAt,
		BigDecimal ticketPrice, int seatsAvailable) {
}
