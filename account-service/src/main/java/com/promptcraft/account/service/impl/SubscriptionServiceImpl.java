package com.promptcraft.account.service.impl;

import com.promptcraft.common.error.exceptions.ResourceNotFoundException;
import com.promptcraft.account.dto.subscription.SubscriptionResponse;
import com.promptcraft.common.dto.PlanDto;
import com.promptcraft.account.entity.Plan;
import com.promptcraft.account.entity.Subscription;
import com.promptcraft.account.entity.User;
import com.promptcraft.common.enums.SubscriptionStatus;
import com.promptcraft.account.mapper.SubscriptionMapper;
import com.promptcraft.account.repository.PlanRepository;
import com.promptcraft.account.repository.SubscriptionRepository;
import com.promptcraft.account.repository.UserRepository;
import com.promptcraft.common.security.AuthUtil;
import com.promptcraft.account.service.SubscriptionService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Set;

@Service
@Slf4j
@RequiredArgsConstructor
public class SubscriptionServiceImpl implements SubscriptionService {

    private final AuthUtil authUtil;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionMapper subscriptionMapper;
    private final UserRepository userRepository;
    private final PlanRepository planRepository;

    /** Ceiling used when the user has no active subscription. */
    @Value("${app.free-tier.max-projects:3}")
    private Integer freeTierMaxProjects;

    @Value("${app.free-tier.max-tokens-per-day:50000}")
    private Integer freeTierMaxTokensPerDay;

    @Override
    public SubscriptionResponse getCurrentSusbscription() {
        Long userId = authUtil.getCurrentUserId();
//        var currentSubscription = subscriptionRepository.findByUserIdAndStatus(userId, Set.of(
        var currentSubscription = subscriptionRepository.findByUserIdAndStatusIn(userId, Set.of(
                SubscriptionStatus.ACTIVE, SubscriptionStatus.PAST_DUE,
                SubscriptionStatus.TRAILING
        )).orElse(
                new Subscription()
        );

        return subscriptionMapper.toSubscriptionResponse(currentSubscription);
    }

    @Override
    public void activateSubscription(Long userId, Long planId, String subscriptionId, String customerId) {
        boolean exists = subscriptionRepository.existsByStripeSubscriptionId(subscriptionId);
        if(exists) return;

        User user = getUser(userId);
        Plan plan = getPlan(planId);

        Subscription subscription = Subscription.builder()
                .user(user)
                .plan(plan)
                .stripeSubscriptionId(subscriptionId)
                .status(SubscriptionStatus.INCOMPLETE)
                .build();

        subscriptionRepository.save(subscription);

    }

    @Override
    @Transactional
    public void updateSubscription(String subId, SubscriptionStatus status, Instant periodStart, Instant periodEnd, Boolean cancelAtPeriodEnd, Long planId) {
        Subscription subscription = getSubscription(subId);
        boolean hasSubscriptionBeenUpdated = false;

        if(status != null && status != subscription.getStatus()){
            subscription.setStatus(status);
            hasSubscriptionBeenUpdated = true;
        }

        //could check for each of the below fields too like i did above, but didn't
//        subscription.setCurrentPeriodStart(periodStart);
//        subscription.setCurrentPeriodEnd(periodEnd);
//        subscription.setCanceledAtPeriodEnd(cancelAtPeriodEnd);
//        subscription.setPlan(getPlan(planId));
        if(periodStart != null && !periodStart.equals(subscription.getCurrentPeriodStart())) {
            subscription.setCurrentPeriodStart(periodStart);
            hasSubscriptionBeenUpdated = true;
        }
        if(periodEnd != null && !periodEnd.equals(subscription.getCurrentPeriodEnd())) {
            subscription.setCurrentPeriodEnd(periodEnd);
            hasSubscriptionBeenUpdated = true;
        }
        if(cancelAtPeriodEnd != null && cancelAtPeriodEnd != subscription.getCanceledAtPeriodEnd()) {
            subscription.setCanceledAtPeriodEnd(cancelAtPeriodEnd);
            hasSubscriptionBeenUpdated = true;
        }
        if(planId != null) {
            Plan newPlan = getPlan(planId);
            if(!newPlan.equals(subscription.getPlan())) {
                subscription.setPlan(newPlan);
                hasSubscriptionBeenUpdated = true;
            }
        }

        if(hasSubscriptionBeenUpdated){
            log.debug("Subscription has been updated: {}", subId);
            subscriptionRepository.save(subscription);
        }
    }

    @Override
    public void cancelSubscription(String subId) {
        Subscription subscription = getSubscription(subId);
        subscription.setStatus(SubscriptionStatus.CANCELLED);
        subscriptionRepository.save(subscription);
    }

    @Override
    public void renewSubscriptionPeriod(String subId, Instant periodStart, Instant periodEnd) {

        Subscription subscription = getSubscription(subId);
        Instant newStart = periodStart != null ? periodStart : subscription.getCurrentPeriodStart();
        subscription.setCurrentPeriodStart(newStart);
        subscription.setCurrentPeriodEnd(periodEnd);

        if(subscription.getStatus() == SubscriptionStatus.PAST_DUE || subscription.getStatus() == SubscriptionStatus.INCOMPLETE) {
            subscription.setStatus(SubscriptionStatus.ACTIVE);
        }

        subscriptionRepository.save(subscription);
    }

    @Override
    public void markSubscriptionPastDue(String subId) {
        Subscription subscription = getSubscription(subId);
        if(subscription.getStatus() == SubscriptionStatus.PAST_DUE) {
            log.debug("Subscription already past due: {}", subId);
            return;
        }

        subscription.setStatus(SubscriptionStatus.PAST_DUE);
        subscriptionRepository.save(subscription);

        //TODO: notify user via email/notif
    }

    @Override
    public PlanDto getCurrentSubscribedPlanByUser() {

        SubscriptionResponse current = getCurrentSusbscription();

        if (current.plan() != null) {
            var plan = current.plan();
            return new PlanDto(plan.id(), plan.name(), plan.maxProjects(),
                    plan.maxTokensPerDay(), plan.maxPreviews());
        }

        return new PlanDto(null, "Free", freeTierMaxProjects, freeTierMaxTokensPerDay, 0);
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User ", userId.toString()));
    }

    private Plan getPlan(Long planId) {
        return planRepository.findById(planId)
                .orElseThrow(() -> new ResourceNotFoundException("User ", planId.toString()));
    }

    private Subscription getSubscription(String subId) {
        return subscriptionRepository.findByStripeSubscriptionId(subId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription ", subId));
    }
}
