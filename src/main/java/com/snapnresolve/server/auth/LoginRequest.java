package com.snapnresolve.server.auth;

import jakarta.validation.constraints.NotBlank;

/**
 * What the app sends to log in.
 * JSON: { "email": "...", "password": "..." }
 */
public record LoginRequest(
        @NotBlank(message = "Please enter your email.")
        String email,

        @NotBlank(message = "Please enter your password.")
        String password) {
}
