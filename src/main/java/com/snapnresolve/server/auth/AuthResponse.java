package com.snapnresolve.server.auth;

import com.snapnresolve.server.user.UserResponse;

/**
 * What signup and login send back.
 * JSON: { "token": "eyJ...", "user": { "id": 1, "full_name": "...", "email": "...", "role": "user" } }
 */
public record AuthResponse(String token, UserResponse user) {
}
