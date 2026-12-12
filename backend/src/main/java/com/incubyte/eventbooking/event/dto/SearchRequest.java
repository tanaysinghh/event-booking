package com.incubyte.eventbooking.event.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Locale;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;

import com.incubyte.eventbooking.event.Category;
import com.incubyte.eventbooking.event.SearchCriteria;

/** Query parameters of GET /api/events/search; all optional (E5). Dates need an offset, as in request bodies. */
public record SearchRequest(
		@Size(max = 120) String name,
		@Size(max = 120) String venue,
		@Pattern(regexp = "(?i)CONCERT|CONFERENCE|SPORTS|THEATRE|OTHER",
				message = "must be one of CONCERT, CONFERENCE, SPORTS, THEATRE, OTHER") String category,
		@DateTimeFormat(iso = ISO.DATE_TIME) OffsetDateTime from,
		@DateTimeFormat(iso = ISO.DATE_TIME) OffsetDateTime to,
		@DecimalMin("0") BigDecimal minPrice,
		@DecimalMin("0") BigDecimal maxPrice) {

	public SearchCriteria criteria() {
		return new SearchCriteria(blankToNull(name), blankToNull(venue),
				category == null ? null : Category.valueOf(category.toUpperCase(Locale.ROOT)),
				from == null ? null : from.toInstant(), to == null ? null : to.toInstant(), minPrice, maxPrice);
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}

}
