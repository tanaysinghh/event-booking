package com.incubyte.eventbooking.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import com.incubyte.eventbooking.common.ApiException;
import com.incubyte.eventbooking.common.ErrorCode;

@ExtendWith(MockitoExtension.class)
class EventServiceTest {

	private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

	@Mock
	private EventRepository events;

	private EventService service;

	@BeforeEach
	void setUp() {
		service = new EventService(events, Clock.fixed(NOW, ZoneOffset.UTC));
	}

	@Test
	void creatingAnEventThatStartsInThePastIsRejected() {
		assertThatThrownBy(() -> service.create(details("CODE", NOW.minusSeconds(1)), 10))
			.isInstanceOfSatisfying(ApiException.class, e -> {
				assertThat(e.code()).isEqualTo(ErrorCode.VALIDATION_FAILED);
				assertThat(e.field()).isEqualTo("startsAt");
			});
		verifyNoInteractions(events);
	}

	@Test
	void creatingAnEventThatStartsExactlyNowIsRejected() {
		assertThatThrownBy(() -> service.create(details("CODE", NOW), 10)).isInstanceOf(ApiException.class);
	}

	@Test
	void aCodeTheDatabaseReportsAsDuplicateIsRejectedAsTaken() {
		when(events.insert(any(), anyInt(), any())).thenThrow(new DuplicateKeyException("events_code_uk"));

		assertThatThrownBy(() -> service.create(details("CODE", NOW.plusSeconds(60)), 10))
			.isInstanceOfSatisfying(ApiException.class,
					e -> assertThat(e.code()).isEqualTo(ErrorCode.EVENT_CODE_TAKEN));
	}

	@Test
	void searchingWithFromAfterToIsRejected() {
		var criteria = new SearchCriteria(null, null, null, NOW.plusSeconds(60), NOW, null, null);

		assertThatThrownBy(() -> service.search(criteria, 0, 20))
			.isInstanceOfSatisfying(ApiException.class, e -> {
				assertThat(e.code()).isEqualTo(ErrorCode.VALIDATION_FAILED);
				assertThat(e.field()).isEqualTo("from");
			});
		verifyNoInteractions(events);
	}

	@Test
	void searchingWithMinPriceAboveMaxPriceIsRejected() {
		var criteria = new SearchCriteria(null, null, null, null, null, new BigDecimal("900"), new BigDecimal("100"));

		assertThatThrownBy(() -> service.search(criteria, 0, 20))
			.isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.field()).isEqualTo("minPrice"));
		verifyNoInteractions(events);
	}

	static EventDetails details(String code, Instant startsAt) {
		return new EventDetails(code, "Name", "Venue", Category.CONCERT, startsAt, new BigDecimal("100.00"));
	}

}
