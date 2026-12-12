package com.incubyte.eventbooking.auth.dto;

/** No role field on purpose: a caller can never choose their own role (A2). */
public record RegisterRequest(String name, String email, String password) {
}
