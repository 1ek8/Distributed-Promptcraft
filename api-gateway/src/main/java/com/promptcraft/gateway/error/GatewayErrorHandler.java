package com.promptcraft.gateway.error;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.webflux.error.ErrorWebExceptionHandler;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.concurrent.TimeoutException;

/**
 * Turns routing failures into the shared error envelope instead of the default
 * JSON body, so clients see one error format regardless of which layer failed.
 */
@Component
@Order(-2)
@Slf4j
@RequiredArgsConstructor
public class GatewayErrorHandler implements ErrorWebExceptionHandler {

    private final ObjectMapper objectMapper;

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {

        HttpStatus status = statusFor(ex);

        log.error("gateway.error path={} status={} message={}",
                exchange.getRequest().getURI().getPath(), status, ex.getMessage());

        return GatewayErrorWriter.write(exchange, status, messageFor(ex), objectMapper);
    }

    private HttpStatus statusFor(Throwable ex) {

        if (ex instanceof ResponseStatusException responseStatus) {
            HttpStatus resolved = HttpStatus.resolve(responseStatus.getStatusCode().value());
            return resolved != null ? resolved : HttpStatus.INTERNAL_SERVER_ERROR;
        }
        if (ex instanceof TimeoutException) {
            return HttpStatus.GATEWAY_TIMEOUT;
        }
        if (ex instanceof IllegalStateException && ex.getMessage() != null
                && ex.getMessage().contains("No instances available")) {
            return HttpStatus.SERVICE_UNAVAILABLE;
        }
        return HttpStatus.INTERNAL_SERVER_ERROR;
    }

    private String messageFor(Throwable ex) {
        if (statusFor(ex) == HttpStatus.SERVICE_UNAVAILABLE) {
            return "No available instance for this service";
        }
        if (statusFor(ex) == HttpStatus.GATEWAY_TIMEOUT) {
            return "The upstream service did not respond in time";
        }
        return "The request could not be completed";
    }
}
