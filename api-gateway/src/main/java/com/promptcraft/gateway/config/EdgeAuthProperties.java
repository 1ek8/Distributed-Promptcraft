package com.promptcraft.gateway.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Routes that may be called without a token. Kept in configuration so a new
 * public endpoint does not require a code change.
 */
@Component
@ConfigurationProperties(prefix = "gateway.auth")
@Getter
@Setter
public class EdgeAuthProperties {

    private List<String> publicPaths = new ArrayList<>();
}
