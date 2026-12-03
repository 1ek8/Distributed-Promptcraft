package com.promptcraft.gateway.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.promptcraft.common.security.JwtVerifier;
import com.promptcraft.gateway.config.EdgeAuthProperties;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class EdgeAuthFilterTest {

    private static final String SECRET = "a-test-secret-that-is-long-enough-for-hs256-ok";
    private static final SecretKey KEY = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));

    private EdgeAuthFilter filter;

    @BeforeEach
    void setUp() {
        EdgeAuthProperties properties = new EdgeAuthProperties();
        properties.setPublicPaths(List.of(
                "/actuator/health",
                "/api/v1/account/auth/login"));

        filter = new EdgeAuthFilter(new JwtVerifier(SECRET), properties, new ObjectMapper());
    }

    @Test
    void publicPathPassesWithoutAToken() {

        MockServerWebExchange exchange = get("/api/v1/account/auth/login");

        assertTrue(passesThrough(exchange));
        assertNotEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
    }

    @Test
    void protectedPathWithoutATokenIsRejected() {

        MockServerWebExchange exchange = get("/api/v1/workspace/projects");

        assertFalse(passesThrough(exchange));
        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());

        String body = exchange.getResponse().getBodyAsString().block();
        assertTrue(body.contains("401 UNAUTHORIZED"), body);
        assertTrue(body.contains("Authentication required"), body);
    }

    @Test
    void expiredTokenIsRejected() {

        MockServerWebExchange exchange = getWithToken("/api/v1/workspace/projects",
                token(new Date(System.currentTimeMillis() - 60_000)));

        assertFalse(passesThrough(exchange));
        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
        assertTrue(exchange.getResponse().getBodyAsString().block().contains("Invalid or expired token"));
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {

        SecretKey otherKey = Keys.hmacShaKeyFor(
                "another-secret-that-is-also-long-enough-for-hs256".getBytes(StandardCharsets.UTF_8));
        String token = Jwts.builder()
                .subject("user@test.com")
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(otherKey)
                .compact();

        MockServerWebExchange exchange = getWithToken("/api/v1/workspace/projects", token);

        assertFalse(passesThrough(exchange));
        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
    }

    @Test
    void validTokenPasses() {

        MockServerWebExchange exchange = getWithToken("/api/v1/workspace/projects",
                token(new Date(System.currentTimeMillis() + 60_000)));

        assertTrue(passesThrough(exchange));
    }

    @Test
    void preflightRequestPassesWithoutAToken() {

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.method(HttpMethod.OPTIONS, "/api/v1/workspace/projects").build());

        assertTrue(passesThrough(exchange));
    }

    private MockServerWebExchange get(String path) {
        return MockServerWebExchange.from(MockServerHttpRequest.get(path).build());
    }

    private MockServerWebExchange getWithToken(String path, String token) {
        return MockServerWebExchange.from(
                MockServerHttpRequest.get(path)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .build());
    }

    private String token(Date expiration) {
        return Jwts.builder()
                .subject("user@test.com")
                .claim("userId", "7")
                .expiration(expiration)
                .signWith(KEY)
                .compact();
    }

    /** Runs the filter and reports whether the request continued to the next step. */
    private boolean passesThrough(MockServerWebExchange exchange) {
        AtomicBoolean continued = new AtomicBoolean(false);
        WebFilterChain chain = e -> {
            continued.set(true);
            return Mono.empty();
        };
        filter.filter(exchange, chain).block();
        return continued.get();
    }
}
