package com.incubyte.eventbooking.event.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Locale;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.incubyte.eventbooking.event.Category;
import com.incubyte.eventbooking.event.EventDetails;

/**
 * PUT body: the same rules as create (E2) but no seats field. Seats change only through add-seats, bookings and
 * cancellations, which are relative updates, so an edit can never overwrite a concurrent booking (E7, D-12).
 */
public record EventUpdateRequest(
		@NotNull @Pattern(regexp = "[A-Z0-9-]{3,20}", message = "must be 3-20 characters of A-Z, 0-9 and -") String code,
		@NotBlank @Size(max = 120) String name,
		@NotBlank @Size(max = 120) String venue,
		@NotNull @Pattern(regexp = "(?i)CONCERT|CONFERENCE|SPORTS|THEATRE|OTHER",
				message = "must be one of CONCERT, CONFERENCE, SPORTS, THEATRE, OTHER") String category,
		@NotNull OffsetDateTime startsAt,
		@NotNull @DecimalMin("0") @DecimalMax("1000000") @Digits(integer = 7, fraction = 2) BigDecimal ticketPrice) {

	public EventUpdateRequest {
		code = code == null ? null : code.trim().toUpperCase(Locale.ROOT);
	}

	public EventDetails details() {
		return new EventDetails(code, name, venue, Category.valueOf(category.toUpperCase(Locale.ROOT)),
				startsAt.toInstant(), ticketPrice);
	}

}
