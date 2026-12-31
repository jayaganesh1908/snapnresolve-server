package com.snapnresolve.server.auth;

import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.snapnresolve.server.user.User;
import com.snapnresolve.server.user.UserRepository;
import com.snapnresolve.server.user.UserResponse;

/**
 * The signup and login rules.
 */
@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokens;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, TokenService tokens) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokens = tokens;
    }

    /** New accounts are always students (role "user"). Admins and technicians are made separately. */
    @Transactional
    public AuthResponse signup(SignupRequest request) {
        String email = cleanEmail(request.email());
        if (users.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists.");
        }
        String hash = passwordEncoder.encode(request.password());   // scramble the password
        User user = users.save(new User(request.fullName().trim(), email, hash, User.ROLE_USER));
        return new AuthResponse(tokens.createToken(user), UserResponse.from(user));
    }

    public AuthResponse login(LoginRequest request) {
        User user = users.findByEmail(cleanEmail(request.email()))
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password."));
        return new AuthResponse(tokens.createToken(user), UserResponse.from(user));
    }

    public UserResponse me(Long userId) {
        return users.findById(userId)
                .map(UserResponse::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account not found. Please log in again."));
    }

    // " Jai@Gmail.com " and "jai@gmail.com" are the same account
    private static String cleanEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
