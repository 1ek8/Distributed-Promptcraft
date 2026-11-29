package com.promptcraft.intelligence.service;

import com.promptcraft.intelligence.dto.usage.UsageTodayResponse;

public interface UsageService {

    void recordTokenUsage(Long userId, int tokens);

    void checkDailyTokensUsage();

    UsageTodayResponse getTodayUsage();
}
