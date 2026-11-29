package com.promptcraft.account.service;
import com.promptcraft.account.dto.subscription.SubscriptionResponse;
import com.promptcraft.common.dto.PlanDto;
import com.promptcraft.common.enums.SubscriptionStatus;

import java.time.Instant;

public interface SubscriptionService {

    SubscriptionResponse getCurrentSusbscription();

    void activateSubscription(Long userId, Long planId, String subscriptionId, String customerId);

    void updateSubscription(String subId, SubscriptionStatus status, Instant periodStart, Instant periodEnd, Boolean cancelAtPeriodEnd, Long planId);

    void cancelSubscription(String subId);

    void renewSubscriptionPeriod(String subId, Instant periodStart, Instant periodEnd);

    void markSubscriptionPastDue(String subId);

    /**
     * Current plan for the authenticated user, or the free tier when there is no
     * active subscription. Used by the workspace service to decide project limits.
     */
    PlanDto getCurrentSubscribedPlanByUser();
}
