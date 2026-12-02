package com.promptcraft.gateway.config;

import com.promptcraft.common.security.JwtVerifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class JwtConfig {

    /**
     * Same verifier the services use, so the gateway and the services agree on
     * what a valid token is.
     */
    @Bean
    public JwtVerifier jwtVerifier(@Value("${jwt.secret-key}") String secretKey) {
        return new JwtVerifier(secretKey);
    }
}
