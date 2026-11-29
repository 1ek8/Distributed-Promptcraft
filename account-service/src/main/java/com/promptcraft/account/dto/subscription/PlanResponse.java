package com.promptcraft.account.dto.subscription;

public record PlanResponse(
        Long id,

        String name,

        String stripePriceId,

        Integer maxProjects,

        Integer maxTokensPerDay,

        Integer maxPreviews,

        Boolean active,

        String price
) {
}
