package com.snapnresolve.server.common;

import org.springframework.security.oauth2.jwt.Jwt;

import com.snapnresolve.server.user.User;

/**
 * Who is asking: the user id and role, read from the login token.
 * Every service method gets a Viewer so it can decide what this person may see or do.
 */
public record Viewer(Long id, String role) {

    public static Viewer of(Jwt jwt) {
        return new Viewer(Long.valueOf(jwt.getSubject()), jwt.getClaimAsString("role"));
    }

    public boolean isAdmin() {
        return User.ROLE_ADMIN.equals(role);
    }

    public boolean isTechnician() {
        return User.ROLE_TECHNICIAN.equals(role);
    }
}
