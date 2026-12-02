package com.promptcraft.common.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

class JwtVerifierTest {

    private static final String SECRET = "a-test-secret-that-is-long-enough-for-hs256-ok";
    private static final SecretKey KEY = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));

    private final JwtVerifier verifier = new JwtVerifier(SECRET);

    @Test
    void returnsClaimsForAValidToken() {

        String token = Jwts.builder()
                .subject("user@test.com")
                .claim("userId", "7")
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(KEY)
                .compact();

        Claims claims = verifier.verify(token);

        assertEquals("user@test.com", claims.getSubject());
        assertEquals("7", claims.get("userId", String.class));
    }

    @Test
    void rejectsAnExpiredToken() {

        String token = Jwts.builder()
                .subject("user@test.com")
                .expiration(new Date(System.currentTimeMillis() - 60_000))
                .signWith(KEY)
                .compact();

        assertThrows(io.jsonwebtoken.ExpiredJwtException.class, () -> verifier.verify(token));
    }

    @Test
    void rejectsATokenSignedWithAnotherSecret() {

        SecretKey otherKey = Keys.hmacShaKeyFor(
                "another-secret-that-is-also-long-enough-for-hs256".getBytes(StandardCharsets.UTF_8));
        String token = Jwts.builder()
                .subject("user@test.com")
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(otherKey)
                .compact();

        assertThrows(io.jsonwebtoken.JwtException.class, () -> verifier.verify(token));
    }
}
