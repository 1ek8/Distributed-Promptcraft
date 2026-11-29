package com.promptcraft.intelligence.config;

import com.promptcraft.common.client.JwtForwardingInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class RestClientConfig {

    @Bean
    public RestClient accountRestClient(@Value("${services.account.url:http://localhost:9050}") String accountUrl) {
        return RestClient.builder()
                .baseUrl(accountUrl)
                .requestInterceptor(new JwtForwardingInterceptor())
                .build();
    }

    @Bean
    public RestClient workspaceRestClient(@Value("${services.workspace.url:http://localhost:9020}") String workspaceUrl) {
        return RestClient.builder()
                .baseUrl(workspaceUrl)
                .requestInterceptor(new JwtForwardingInterceptor())
                .build();
    }
}
