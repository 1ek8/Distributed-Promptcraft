package com.promptcraft.workspace.client;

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

    /**
     * Current plan for the caller. The account service wraps every response in
     * ApiResponse, so the PlanDto sits under "data".
     */
    public PlanDto getCurrentPlan() {

        ApiResponse<PlanDto> response = accountRestClient.get()
                .uri("/account/internal/v1/billing/current-plan")
                .retrieve()
                .body(new ParameterizedTypeReference<ApiResponse<PlanDto>>() {});

        if (response == null || response.getData() == null) {
            log.warn("Account service returned no plan for the current user");
            return null;
        }

        return response.getData();
    }
}
