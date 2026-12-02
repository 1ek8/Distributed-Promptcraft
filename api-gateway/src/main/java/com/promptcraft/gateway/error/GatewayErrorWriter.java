package com.promptcraft.gateway.error;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Writes the same {@code {error:{status,message,timestamp}}} envelope the
 * services use, so a client handles gateway failures exactly like service
 * failures.
 */
public final class GatewayErrorWriter {

    private GatewayErrorWriter() {
    }

    public static Mono<Void> write(ServerWebExchange exchange, HttpStatus status,
                                   String message, ObjectMapper objectMapper) {

        ServerHttpResponse response = exchange.getResponse();
        if (response.isCommitted()) {
            return Mono.empty();
        }

        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);

        byte[] body;
        try {
            // Same shape the services produce, including the "401 UNAUTHORIZED"
            // status string, so clients parse one error format.
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("status", status.value() + " " + status.name());
            error.put("message", message);
            error.put("timestamp", Instant.now().toString());
            body = objectMapper.writeValueAsBytes(Map.of("error", error));
        } catch (Exception e) {
            body = ("{\"error\":{\"status\":\"" + status + "\",\"message\":\""
                    + message.replace("\"", "'") + "\"}}").getBytes(StandardCharsets.UTF_8);
        }

        return response.writeWith(Mono.just(response.bufferFactory().wrap(body)));
    }
}
