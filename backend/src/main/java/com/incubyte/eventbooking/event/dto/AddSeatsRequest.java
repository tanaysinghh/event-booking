package com.incubyte.eventbooking.event.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record AddSeatsRequest(@NotNull @Min(1) @Max(1_000_000) Integer seats) {
}
