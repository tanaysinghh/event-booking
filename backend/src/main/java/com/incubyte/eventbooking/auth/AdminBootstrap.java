package com.incubyte.eventbooking.auth;

import java.time.Clock;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class AdminBootstrap {

	public AdminBootstrap(UserRepository users, PasswordEncoder encoder, Clock clock) {
	}

	public void ensureAdmin(String name, String email, String password) {
		throw new UnsupportedOperationException("not implemented yet");
	}

}
