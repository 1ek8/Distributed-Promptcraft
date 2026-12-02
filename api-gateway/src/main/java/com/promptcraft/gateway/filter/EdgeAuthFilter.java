package com.promptcraft.gateway.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.promptcraft.common.security.JwtVerifier;
import com.promptcraft.gateway.config.EdgeAuthProperties;
import com.promptcraft.gateway.error.GatewayErrorWriter;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * Rejects unauthenticated requests at the edge, before they reach a service.
 * The services keep their own checks as well: the gateway is a fast gate, not
 * the only one.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class EdgeAuthFilter implements WebFilter, Ordered {

    private static final String BEARER = "Bearer ";

    private final JwtVerifier jwtVerifier;
    private final EdgeAuthProperties properties;
    private final ObjectMapper objectMapper;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {

        String path = exchange.getRequest().getURI().getPath();

        if (HttpMethod.OPTIONS.equals(exchange.getRequest().getMethod()) || isPublic(path)) {
            return chain.filter(exchange);
        }

        String authorization = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authorization == null || !authorization.startsWith(BEARER)) {
            return unauthorized(exchange, "Authentication required");
        }

        try {
            jwtVerifier.verify(authorization.substring(BEARER.length()));
        } catch (JwtException | IllegalArgumentException e) {
            log.info("gateway.auth.rejected path={} reason={}", path, e.getMessage());
            return unauthorized(exchange, "Invalid or expired token");
        }

        return chain.filter(exchange);
    }

    private boolean isPublic(String path) {
        return properties.getPublicPaths().stream()
                .anyMatch(pattern -> pathMatcher.match(pattern, path));
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange, String message) {
        return GatewayErrorWriter.write(exchange, HttpStatus.UNAUTHORIZED, message, objectMapper);
    }

    /** Runs after the request id filter, before routing. */
    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 10;
    }
}
