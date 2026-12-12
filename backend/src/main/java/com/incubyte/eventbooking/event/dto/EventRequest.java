package com.incubyte.eventbooking.event.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Locale;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.incubyte.eventbooking.event.Category;
import com.incubyte.eventbooking.event.EventDetails;

/**
 * Create body (E2). startsAt must carry an offset, so the instant is never ambiguous (D-08). Category is a string
 * so an unknown value is a field error rather than an unreadable body.
 */
public record EventRequest(
		@NotNull @Pattern(regexp = "[A-Z0-9-]{3,20}", message = "must be 3-20 characters of A-Z, 0-9 and -") String code,
		@NotBlank @Size(max = 120) String name,
		@NotBlank @Size(max = 120) String venue,
		@NotNull @Pattern(regexp = "(?i)CONCERT|CONFERENCE|SPORTS|THEATRE|OTHER",
				message = "must be one of CONCERT, CONFERENCE, SPORTS, THEATRE, OTHER") String category,
		@NotNull OffsetDateTime startsAt,
		@NotNull @DecimalMin("0") @DecimalMax("1000000") @Digits(integer = 7, fraction = 2) BigDecimal ticketPrice,
		@NotNull @Min(0) @Max(1_000_000) Integer seatsAvailable) {

	/** Codes are compared ignoring case and surrounding spaces, so they are stored trimmed and upper-cased (E3). */
	public EventRequest {
		code = code == null ? null : code.trim().toUpperCase(Locale.ROOT);
	}

	public EventDetails details() {
		return new EventDetails(code, name, venue, Category.valueOf(category.toUpperCase(Locale.ROOT)),
				startsAt.toInstant(), ticketPrice);
	}

}
