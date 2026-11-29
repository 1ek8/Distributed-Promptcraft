package com.promptcraft.intelligence.config;

import com.promptcraft.common.client.JwtForwardingInterceptor;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
public class RestClientConfig {

    @Bean
    public RestClient accountRestClient(
            @Value("${services.account.url:http://localhost:9050}") String accountUrl,
            @Value("${services.account.connect-timeout-ms:2000}") long connectTimeoutMs,
            @Value("${services.account.read-timeout-ms:10000}") long readTimeoutMs) {

        return buildClient(accountUrl, connectTimeoutMs, readTimeoutMs);
    }

    @Bean
    public RestClient workspaceRestClient(
            @Value("${services.workspace.url:http://localhost:9020}") String workspaceUrl,
            @Value("${services.workspace.connect-timeout-ms:2000}") long connectTimeoutMs,
            @Value("${services.workspace.read-timeout-ms:30000}") long readTimeoutMs) {

        return buildClient(workspaceUrl, connectTimeoutMs, readTimeoutMs);
    }

    private RestClient buildClient(String baseUrl, long connectTimeoutMs, long readTimeoutMs) {

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(connectTimeoutMs))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofMillis(readTimeoutMs));

        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .requestInterceptor(new JwtForwardingInterceptor())
                .build();
    }
}
