package com.promptcraft.workspace.client;

import com.promptcraft.common.dto.PlanDto;
import com.promptcraft.common.dto.UserDto;
import com.promptcraft.common.client.HttpRetry;
import com.promptcraft.common.error.ApiResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.Optional;

@Component
@Slf4j
@RequiredArgsConstructor
public class AccountClient {

    private final RestClient accountRestClient;

    /**
     * Current plan for the caller. The account service wraps every response in
     * ApiResponse, so the PlanDto sits under "data".
     */
    public PlanDto getCurrentPlan() {

        ApiResponse<PlanDto> response = HttpRetry.get(() -> accountRestClient.get()
                .uri("/account/internal/v1/billing/current-plan")
                .retrieve()
                .body(new ParameterizedTypeReference<ApiResponse<PlanDto>>() {}), 2, 200);

        if (response == null || response.getData() == null) {
            log.warn("Account service returned no plan for the current user");
            return null;
        }

        return response.getData();
    }

    public Optional<UserDto> getUserByUsername(String username) {

        try {
            ApiResponse<UserDto> response = HttpRetry.get(() -> accountRestClient.get()
                    .uri(uri -> uri.path("/account/internal/v1/users/by-username")
                            .queryParam("username", username)
                            .build())
                    .retrieve()
                    .body(new ParameterizedTypeReference<ApiResponse<UserDto>>() {}), 2, 200);

            return Optional.ofNullable(response).map(ApiResponse::getData);
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        }
    }

    public Optional<UserDto> getUserById(Long userId) {

        try {
            ApiResponse<UserDto> response = HttpRetry.get(() -> accountRestClient.get()
                    .uri("/account/internal/v1/users/{id}", userId)
                    .retrieve()
                    .body(new ParameterizedTypeReference<ApiResponse<UserDto>>() {}), 2, 200);

            return Optional.ofNullable(response).map(ApiResponse::getData);
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        }
    }
}
