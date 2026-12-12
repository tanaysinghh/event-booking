package com.incubyte.eventbooking.auth;

import java.time.Instant;
import java.util.Optional;

import org.springframework.stereotype.Repository;

@Repository
public class UserRepository {

	public User insert(String name, String email, String passwordHash, Role role, Instant createdAt) {
		throw new UnsupportedOperationException("not implemented yet");
	}

	public Optional<User> findByEmail(String email) {
		throw new UnsupportedOperationException("not implemented yet");
	}

}
