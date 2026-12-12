package com.incubyte.eventbooking.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.incubyte.eventbooking.support.ApiIT;

class AdminBootstrapIT extends ApiIT {

	@Autowired
	private AdminBootstrap bootstrap;

	@Autowired
	private UserRepository users;

	@Test
	void createsTheConfiguredAdminOnceEvenWhenRunTwice() {
		bootstrap.ensureAdmin("Ops", "ops@example.com", "admin-pass-123");
		bootstrap.ensureAdmin("Ops", "ops@example.com", "admin-pass-123");

		assertThat(countUsers("ops@example.com")).isEqualTo(1);
		assertThat(users.findByEmail("ops@example.com")).hasValueSatisfying(admin -> {
			assertThat(admin.role()).isEqualTo(Role.ADMIN);
			assertThat(admin.name()).isEqualTo("Ops");
			assertThat(admin.passwordHash()).startsWith("$2");
		});
	}

	@Test
	void storesTheAdminEmailLowerCased() {
		bootstrap.ensureAdmin("Ops", "  Ops@Example.COM ", "admin-pass-123");

		assertThat(users.findByEmail("ops@example.com")).isPresent();
	}

	@Test
	void leavesAnExistingAccountWithThatEmailUnchanged() {
		users.insert("Asha", "asha@example.com", "$2a$10$existing", Role.USER, clock.instant());

		bootstrap.ensureAdmin("Ops", "asha@example.com", "admin-pass-123");

		assertThat(users.findByEmail("asha@example.com")).hasValueSatisfying(user -> {
			assertThat(user.role()).isEqualTo(Role.USER);
			assertThat(user.passwordHash()).isEqualTo("$2a$10$existing");
		});
	}

	@Test
	void createsNothingWhenEmailOrPasswordIsNotConfigured() {
		bootstrap.ensureAdmin("Ops", "", "admin-pass-123");
		bootstrap.ensureAdmin("Ops", "ops@example.com", "");

		assertThat(jdbc.sql("SELECT count(*) FROM users").query(Integer.class).single()).isZero();
	}

	@Test
	void twoInstancesBootstrappingTheSameAdminAtOnceDoNotFail() throws Exception {
		int instances = 8;
		ExecutorService pool = Executors.newFixedThreadPool(instances);
		CountDownLatch start = new CountDownLatch(1);
		List<Future<?>> runs = new ArrayList<>();
		for (int i = 0; i < instances; i++) {
			runs.add(pool.submit(() -> {
				start.await();
				bootstrap.ensureAdmin("Ops", "ops@example.com", "admin-pass-123");
				return null;
			}));
		}
		start.countDown();
		for (Future<?> run : runs) {
			run.get(); // rethrows any startup failure, such as a duplicate-key error
		}
		pool.shutdown();

		assertThat(countUsers("ops@example.com")).isEqualTo(1);
	}

	private int countUsers(String email) {
		return jdbc.sql("SELECT count(*) FROM users WHERE email = :email").param("email", email)
			.query(Integer.class).single();
	}

}
