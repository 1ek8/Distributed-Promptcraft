package com.promptcraft.intelligence.config;

import org.springframework.boot.restclient.RestClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.webclient.WebClientCustomizer;

import java.util.UUID;

/**
 * OpenCode Go rejects requests that do not carry a session id, and asks for a
 * descriptive user agent so it can route and cache efficiently.
 */
@Configuration
public class AiHttpConfig {

    private static final String SESSION_ID = UUID.randomUUID().toString();
    private static final String USER_AGENT = "promptcraft-intelligence/1.0";

    @Bean
    public RestClientCustomizer openCodeRestClientCustomizer() {
        return builder -> builder
                .defaultHeader("x-opencode-session", SESSION_ID)
                .defaultHeader("User-Agent", USER_AGENT);
    }

    @Bean
    public WebClientCustomizer openCodeWebClientCustomizer() {
        return builder -> builder
                .defaultHeader("x-opencode-session", SESSION_ID)
                .defaultHeader("User-Agent", USER_AGENT);
    }
}
