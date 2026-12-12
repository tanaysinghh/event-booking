package com.incubyte.eventbooking.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Creates the configured admin at startup; there is no API that creates or promotes admins (A2, A10). */
@Component
class AdminBootstrapRunner implements ApplicationRunner {

	private final AdminBootstrap bootstrap;

	private final String name;

	private final String email;

	private final String password;

	AdminBootstrapRunner(AdminBootstrap bootstrap, @Value("${app.admin.name:Admin}") String name,
			@Value("${app.admin.email:}") String email, @Value("${app.admin.password:}") String password) {
		this.bootstrap = bootstrap;
		this.name = name;
		this.email = email;
		this.password = password;
	}

	@Override
	public void run(ApplicationArguments args) {
		bootstrap.ensureAdmin(name, email, password);
	}

}
