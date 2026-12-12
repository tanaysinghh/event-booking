package com.incubyte.eventbooking.event;

import java.net.URI;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.incubyte.eventbooking.common.PageResponse;
import com.incubyte.eventbooking.event.dto.AddSeatsRequest;
import com.incubyte.eventbooking.event.dto.EventRequest;
import com.incubyte.eventbooking.event.dto.EventResponse;
import com.incubyte.eventbooking.event.dto.EventUpdateRequest;
import com.incubyte.eventbooking.event.dto.SearchRequest;

@RestController
@RequestMapping("/api/events")
class EventController {

	private final EventService events;

	EventController(EventService events) {
		this.events = events;
	}

	@GetMapping
	PageResponse<EventResponse> listUpcoming(@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return events.listUpcoming(page, size).map(EventResponse::from);
	}

	@GetMapping("/search")
	PageResponse<EventResponse> search(@Valid @ModelAttribute SearchRequest request,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return events.search(request.criteria(), page, size).map(EventResponse::from);
	}

	@PutMapping("/{id}")
	EventResponse update(@PathVariable long id, @Valid @RequestBody EventUpdateRequest request) {
		return EventResponse.from(events.update(id, request.details()));
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@PathVariable long id) {
		events.delete(id);
	}

	@PostMapping("/{id}/add-seats")
	EventResponse addSeats(@PathVariable long id, @Valid @RequestBody AddSeatsRequest request) {
		return EventResponse.from(events.addSeats(id, request.seats()));
	}

	@PostMapping
	ResponseEntity<EventResponse> create(@Valid @RequestBody EventRequest request) {
		Event created = events.create(request.details(), request.seatsAvailable());
		return ResponseEntity.created(URI.create("/api/events/" + created.id())).body(EventResponse.from(created));
	}

}
