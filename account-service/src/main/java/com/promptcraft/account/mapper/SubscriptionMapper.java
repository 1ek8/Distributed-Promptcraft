package com.promptcraft.account.mapper;

import com.promptcraft.account.dto.subscription.PlanResponse;
import com.promptcraft.account.dto.subscription.SubscriptionResponse;
import com.promptcraft.account.entity.Plan;
import com.promptcraft.account.entity.Subscription;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface SubscriptionMapper {

    SubscriptionResponse toSubscriptionResponse(Subscription subscription);

    PlanResponse toPlanResponse(Plan plan);

}
