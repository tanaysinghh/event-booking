package com.incubyte.eventbooking.auth;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class UserRepository {

	private final JdbcClient jdbc;

	public UserRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public User insert(String name, String email, String passwordHash, Role role, Instant createdAt) {
		return jdbc.sql("""
				INSERT INTO users (name, email, password_hash, role, created_at)
				VALUES (:name, :email, :hash, :role, :createdAt)
				RETURNING *""")
			.param("name", name)
			.param("email", email)
			.param("hash", passwordHash)
			.param("role", role.name())
			.param("createdAt", createdAt.atOffset(ZoneOffset.UTC))
			.query(UserRepository::map)
			.single();
	}

	/** Returns true if a row was inserted; an existing email (even one inserted a moment ago) is left alone. */
	public boolean insertIfEmailAbsent(String name, String email, String passwordHash, Role role, Instant createdAt) {
		return jdbc.sql("""
				INSERT INTO users (name, email, password_hash, role, created_at)
				VALUES (:name, :email, :hash, :role, :createdAt)
				ON CONFLICT (email) DO NOTHING""")
			.param("name", name)
			.param("email", email)
			.param("hash", passwordHash)
			.param("role", role.name())
			.param("createdAt", createdAt.atOffset(ZoneOffset.UTC))
			.update() == 1;
	}

	public Optional<User> findByEmail(String email) {
		return jdbc.sql("SELECT * FROM users WHERE email = :email")
			.param("email", email)
			.query(UserRepository::map)
			.optional();
	}

	private static User map(ResultSet rs, int row) throws SQLException {
		return new User(rs.getLong("id"), rs.getString("name"), rs.getString("email"), rs.getString("password_hash"),
				Role.valueOf(rs.getString("role")), rs.getObject("created_at", OffsetDateTime.class).toInstant());
	}

}
