package com.snapnresolve.server.user;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * What the app gets back about a user. It never includes the password hash.
 * JSON: { "id": 1, "full_name": "...", "email": "...", "role": "user" }
 */
public record UserResponse(
        Long id,
        @JsonProperty("full_name") String fullName,
        String email,
        String role) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getFullName(), user.getEmail(), user.getRole());
    }
}
