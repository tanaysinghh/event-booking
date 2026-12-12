package com.incubyte.eventbooking.booking.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** The upper limit (seats available) depends on the event's current state, so the service checks it (B3). */
public record BookRequest(@NotNull @Min(1) Integer tickets) {
}
