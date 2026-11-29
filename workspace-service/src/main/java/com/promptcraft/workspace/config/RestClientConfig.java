package com.promptcraft.workspace.config;

import com.promptcraft.workspace.client.JwtForwardingInterceptor;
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
}
