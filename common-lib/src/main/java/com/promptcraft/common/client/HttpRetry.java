package com.promptcraft.common.client;

import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

import java.util.concurrent.Callable;

/**
 * Tiny retry helper for idempotent GET calls. It only retries network failures and
 * 5xx responses; 4xx errors are business answers and must not be retried.
 */
public final class HttpRetry {

    private HttpRetry() {
    }

    public static <T> T get(Callable<T> call, int attempts, long backoffMillis) {

        RuntimeException last = null;

        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                return call.call();
            } catch (Exception e) {
                RuntimeException current = e instanceof RuntimeException re ? re : new RuntimeException(e);

                if (!isRetryable(current) || attempt == attempts) {
                    throw current;
                }

                last = current;
                try {
                    Thread.sleep(backoffMillis);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw current;
                }
            }
        }

        throw last != null ? last : new IllegalStateException("retry failed without an exception");
    }

    private static boolean isRetryable(RuntimeException e) {
        return e instanceof ResourceAccessException || e instanceof HttpServerErrorException;
    }
}
