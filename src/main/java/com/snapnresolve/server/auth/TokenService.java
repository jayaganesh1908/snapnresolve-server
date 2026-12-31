package com.snapnresolve.server.auth;

import java.time.Duration;
import java.time.Instant;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import com.snapnresolve.server.user.User;

/**
 * Makes the login token (a JWT) after signup or login.
 * The app sends it back with every request, so the server knows who is asking.
 */
@Service
public class TokenService {

    // the token works for 7 days, then the user logs in again
    private static final Duration LIFETIME = Duration.ofDays(7);

    private final JwtEncoder encoder;

    public TokenService(JwtEncoder encoder) {
        this.encoder = encoder;
    }

    public String createToken(User user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("snapnresolve")
                .issuedAt(now)
                .expiresAt(now.plus(LIFETIME))
                .subject(String.valueOf(user.getId()))   // who: the user's id
                .claim("email", user.getEmail())
                .claim("role", user.getRole())           // what they may do
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
