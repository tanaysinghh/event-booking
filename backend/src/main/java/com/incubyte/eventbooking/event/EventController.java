package com.incubyte.eventbooking.event;

import java.net.URI;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.incubyte.eventbooking.common.PageResponse;
import com.incubyte.eventbooking.event.dto.EventRequest;
import com.incubyte.eventbooking.event.dto.EventResponse;
import com.incubyte.eventbooking.event.dto.SearchRequest;

@RestController
@RequestMapping("/api/events")
class EventController {

	private final EventService events;

	EventController(EventService events) {
		this.events = events;
	}

	@GetMapping
	PageResponse<EventResponse> listUpcoming() {
		return events.listUpcoming(0, 20).map(EventResponse::from);
	}

	@GetMapping("/search")
	PageResponse<EventResponse> search(@Valid @ModelAttribute SearchRequest request) {
		return events.search(request.criteria(), 0, 20).map(EventResponse::from);
	}

	@PostMapping
	ResponseEntity<EventResponse> create(@Valid @RequestBody EventRequest request) {
		Event created = events.create(request.details(), request.seatsAvailable());
		return ResponseEntity.created(URI.create("/api/events/" + created.id())).body(EventResponse.from(created));
	}

}
