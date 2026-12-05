package com.promptcraft.intelligence.config;

import com.promptcraft.common.client.JwtForwardingInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalancerInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Scope;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
public class RestClientConfig {

    /**
     * Boot 4 does not auto-configure a RestClient.Builder without the restclient
     * module, and it must not be @LoadBalanced: Eureka builds its own client from
     * this bean and would try to resolve http://localhost as a service.
     */
    @Bean
    @Scope("prototype")
    public RestClient.Builder restClientBuilder() {
        return RestClient.builder();
    }

    @Bean
    public RestClient accountRestClient(
            RestClient.Builder builder,
            LoadBalancerInterceptor loadBalancerInterceptor,
            @Value("${services.account.url:lb://account-service}") String accountUrl,
            @Value("${services.account.connect-timeout-ms:2000}") long connectTimeoutMs,
            @Value("${services.account.read-timeout-ms:10000}") long readTimeoutMs) {

        return buildClient(builder, loadBalancerInterceptor, accountUrl, connectTimeoutMs, readTimeoutMs);
    }

    @Bean
    public RestClient workspaceRestClient(
            RestClient.Builder builder,
            LoadBalancerInterceptor loadBalancerInterceptor,
            @Value("${services.workspace.url:lb://workspace-service}") String workspaceUrl,
            @Value("${services.workspace.connect-timeout-ms:2000}") long connectTimeoutMs,
            @Value("${services.workspace.read-timeout-ms:30000}") long readTimeoutMs) {

        return buildClient(builder, loadBalancerInterceptor, workspaceUrl, connectTimeoutMs, readTimeoutMs);
    }

    private RestClient buildClient(RestClient.Builder builder,
                                   LoadBalancerInterceptor loadBalancerInterceptor,
                                   String baseUrl, long connectTimeoutMs, long readTimeoutMs) {

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(connectTimeoutMs))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofMillis(readTimeoutMs));

        RestClient.Builder client = builder
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .requestInterceptor(new JwtForwardingInterceptor());

        // lb:// needs the registry; a plain http://host is Kubernetes DNS and
        // must not be sent through the load balancer.
        if (baseUrl.startsWith("lb://")) {
            client = client.requestInterceptor(loadBalancerInterceptor);
        }

        return client.build();
    }
}
