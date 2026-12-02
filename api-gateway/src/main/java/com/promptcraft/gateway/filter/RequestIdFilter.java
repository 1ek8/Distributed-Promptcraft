package com.promptcraft.gateway.filter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.util.UUID;

/**
 * Gives every request an id (reusing an upstream one when present), forwards it
 * to the service and logs one line per request with status and duration.
 */
@Component
@Slf4j
public class RequestIdFilter implements WebFilter, Ordered {

    public static final String HEADER = "X-Request-Id";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {

        String incoming = exchange.getRequest().getHeaders().getFirst(HEADER);
        String requestId = incoming != null && !incoming.isBlank()
                ? incoming
                : UUID.randomUUID().toString();

        ServerHttpRequest request = exchange.getRequest().mutate()
                .header(HEADER, requestId)
                .build();

        ServerWebExchange mutated = exchange.mutate().request(request).build();
        mutated.getResponse().getHeaders().set(HEADER, requestId);

        long started = System.currentTimeMillis();

        return chain.filter(mutated)
                .doFinally(signal -> log.info("gateway.request method={} path={} status={} durationMs={} requestId={}",
                        request.getMethod(),
                        request.getURI().getPath(),
                        mutated.getResponse().getStatusCode(),
                        System.currentTimeMillis() - started,
                        requestId));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
