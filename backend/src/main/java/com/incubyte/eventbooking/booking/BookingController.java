package com.incubyte.eventbooking.booking;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.incubyte.eventbooking.booking.dto.BookingResponse;
import com.incubyte.eventbooking.booking.dto.BookRequest;

@RestController
class BookingController {

	private final BookingService bookings;

	BookingController(BookingService bookings) {
		this.bookings = bookings;
	}

	@PostMapping("/api/events/{eventId}/book")
	@ResponseStatus(HttpStatus.CREATED)
	BookingResponse book(@PathVariable long eventId, @Valid @RequestBody BookRequest request, @AuthenticationPrincipal Jwt jwt) {
		return BookingResponse.from(bookings.book(userId(jwt), eventId, request.tickets()));
	}

	@GetMapping("/api/bookings/me")
	List<BookingResponse> myBookings(@AuthenticationPrincipal Jwt jwt) {
		return bookings.bookingsOf(userId(jwt)).stream().map(BookingResponse::from).toList();
	}

	@PostMapping("/api/bookings/{bookingId}/cancel")
	BookingResponse cancel(@PathVariable long bookingId, @AuthenticationPrincipal Jwt jwt) {
		return BookingResponse.from(bookings.cancel(userId(jwt), bookingId));
	}

	// The token's subject is the user id (A7); the caller cannot book on someone else's behalf.
	private static long userId(Jwt jwt) {
		return Long.parseLong(jwt.getSubject());
	}

}
