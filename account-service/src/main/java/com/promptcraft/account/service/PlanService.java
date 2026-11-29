package com.promptcraft.account.service;

import com.promptcraft.account.dto.subscription.PlanResponse;
import org.jspecify.annotations.Nullable;

import java.util.List;

public interface PlanService {
//    PlanResponse getAllActivePlans();
    List<PlanResponse> getAllActivePlans();
}
