package com.incubyte.eventbooking.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;

import com.incubyte.eventbooking.support.ApiIT;

class UserRepositoryIT extends ApiIT {

	@Autowired
	private UserRepository users;

	@Test
	void savesAUserAndFindsItByEmail() {
		User saved = users.insert("Asha", "asha@example.com", "$2a$10$hash", Role.USER, clock.instant());

		assertThat(saved.id()).isPositive();
		assertThat(users.findByEmail("asha@example.com")).contains(saved);
	}

	@Test
	void databaseRejectsASecondUserWithTheSameEmail() {
		users.insert("Asha", "asha@example.com", "$2a$10$hash", Role.USER, clock.instant());

		assertThatThrownBy(() -> users.insert("Other", "asha@example.com", "$2a$10$hash", Role.USER, clock.instant()))
			.isInstanceOf(DuplicateKeyException.class);
	}

	@Test
	void databaseRejectsAnEmailThatIsNotLowerCase() {
		assertThatThrownBy(() -> users.insert("Asha", "Asha@Example.com", "$2a$10$hash", Role.USER, clock.instant()))
			.isInstanceOf(DataIntegrityViolationException.class);
	}

}
