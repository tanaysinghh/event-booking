package com.incubyte.eventbooking.auth;

import java.time.Instant;

public record User(long id, String name, String email, String passwordHash, Role role, Instant createdAt) {
}
