package com.incubyte.eventbooking.event;

import java.math.BigDecimal;
import java.time.Instant;

/** Search filters; every field is optional (null means "any") and they combine with AND (E5). */
public record SearchCriteria(String name, String venue, Category category, Instant from, Instant to,
		BigDecimal minPrice, BigDecimal maxPrice) {

	public static final SearchCriteria NONE = new SearchCriteria(null, null, null, null, null, null, null);

}
