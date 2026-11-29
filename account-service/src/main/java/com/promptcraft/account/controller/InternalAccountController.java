package com.promptcraft.account.controller;

import com.promptcraft.account.service.SubscriptionService;
import com.promptcraft.common.dto.PlanDto;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Internal endpoints called by other services, not by the browser.
 * They still need the caller's JWT, which is what tells us which user to look at.
 */
@RestController
@RequestMapping("/internal/v1")
@RequiredArgsConstructor
public class InternalAccountController {

    private final SubscriptionService subscriptionService;

    @GetMapping("/billing/current-plan")
    public PlanDto getCurrentPlan() {
        return subscriptionService.getCurrentSubscribedPlanByUser();
    }
}
