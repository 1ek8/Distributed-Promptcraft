package com.promptcraft.account.repository;

import com.promptcraft.account.dto.subscription.SubscriptionResponse;
import com.promptcraft.account.entity.Subscription;
import com.promptcraft.common.enums.SubscriptionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.Set;

@Repository
public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {

//    Optional<Subscription> findByUserIdAndStatus(Long userId, Set<SubscriptionStatus> statusSet);
    Optional<Subscription> findByUserIdAndStatusIn(Long userId, Set<SubscriptionStatus> statusSet);

    boolean existsByStripeSubscriptionId(String subscriptionId);

    Optional<Subscription> findByStripeSubscriptionId(String subId);
}
