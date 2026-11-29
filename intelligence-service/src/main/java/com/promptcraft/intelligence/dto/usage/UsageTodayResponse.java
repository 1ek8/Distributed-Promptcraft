package com.promptcraft.intelligence.dto.usage;

public record UsageTodayResponse(
        Integer tokensUsed,
        Integer tokensLimit
) {
}
