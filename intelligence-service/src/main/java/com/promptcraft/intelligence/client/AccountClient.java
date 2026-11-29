package com.promptcraft.intelligence.client;

import com.promptcraft.common.client.HttpRetry;
import com.promptcraft.common.dto.PlanDto;
import com.promptcraft.common.error.ApiResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
@Slf4j
@RequiredArgsConstructor
public class AccountClient {

    private final RestClient accountRestClient;

    public PlanDto getCurrentPlan() {
        ApiResponse<PlanDto> response = HttpRetry.get(() -> accountRestClient.get()
                .uri("/account/internal/v1/billing/current-plan")
                .retrieve()
                .body(new ParameterizedTypeReference<ApiResponse<PlanDto>>() {}), 2, 200);

        return response != null ? response.getData() : null;
    }
}
