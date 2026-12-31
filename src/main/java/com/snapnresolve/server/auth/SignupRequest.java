package com.snapnresolve.server.auth;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * What the app sends to sign up.
 * JSON: { "full_name": "...", "email": "...", "password": "..." }
 */
public record SignupRequest(
        @JsonProperty("full_name")
        @NotBlank(message = "Please enter your full name.")
        @Size(min = 2, max = 100, message = "Your name must be 2 to 100 characters long.")
        String fullName,

        @NotBlank(message = "Please enter your email.")
        @Email(message = "Please enter a valid email address.")
        String email,

        @NotBlank(message = "Please enter a password.")
        @Size(min = 8, max = 72, message = "Password must be at least 8 characters long.")
        String password) {
}
