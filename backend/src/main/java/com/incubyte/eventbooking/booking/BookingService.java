package com.incubyte.eventbooking.booking;

import java.time.Clock;

import org.springframework.stereotype.Service;

import com.incubyte.eventbooking.event.EventRepository;

@Service
public class BookingService {

	public BookingService(EventRepository events, BookingRepository bookings, Clock clock) {
	}

	public Booking book(long userId, long eventId, int tickets) {
		throw new UnsupportedOperationException("not implemented yet");
	}

}
