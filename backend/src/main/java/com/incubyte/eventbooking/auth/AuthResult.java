package com.incubyte.eventbooking.auth;

public record AuthResult(IssuedToken token, User user) {
}
