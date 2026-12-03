package com.promptcraft.gateway.filter;

import org.junit.jupiter.api.Test;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import static org.junit.jupiter.api.Assertions.*;

class RequestIdFilterTest {

    private final RequestIdFilter filter = new RequestIdFilter();

    @Test
    void generatesAnIdWhenNoneWasSent() {

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/workspace/projects").build());

        filter.filter(exchange, e -> Mono.empty()).block();

        String id = exchange.getResponse().getHeaders().getFirst(RequestIdFilter.HEADER);
        assertNotNull(id);
        assertFalse(id.isBlank());
    }

    @Test
    void keepsAnIncomingId() {

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/workspace/projects")
                        .header(RequestIdFilter.HEADER, "abc-123")
                        .build());

        filter.filter(exchange, e -> Mono.empty()).block();

        assertEquals("abc-123", exchange.getResponse().getHeaders().getFirst(RequestIdFilter.HEADER));
    }
}
