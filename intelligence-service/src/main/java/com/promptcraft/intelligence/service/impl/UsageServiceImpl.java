package com.promptcraft.intelligence.service.impl;

import com.promptcraft.common.dto.PlanDto;
import com.promptcraft.common.security.AuthUtil;
import com.promptcraft.intelligence.client.AccountClient;
import com.promptcraft.intelligence.dto.usage.UsageTodayResponse;
import com.promptcraft.intelligence.entity.UsageLog;
import com.promptcraft.intelligence.repository.UsageLogRepository;
import com.promptcraft.intelligence.service.UsageService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;

@Service
@RequiredArgsConstructor
public class UsageServiceImpl implements UsageService {

    private final UsageLogRepository usageLogRepository;
    private final AuthUtil authUtil;
    private final AccountClient accountClient;

    @Override
    public void recordTokenUsage(Long userId, int tokens) {
        LocalDate today = LocalDate.now();
        UsageLog log = usageLogRepository.findByUserIdAndDate(userId, today)
                .orElseGet(() -> createDailyLog(userId, today));

        log.setTokensUsed(log.getTokensUsed() + tokens);
        usageLogRepository.save(log);
    }

    @Override
    public void checkDailyTokensUsage() {

        Long userId = authUtil.getCurrentUserId();
        PlanDto plan = accountClient.getCurrentPlan();

        if (plan == null || plan.maxTokensPerDay() == null || plan.maxTokensPerDay() <= 0) {
            return;
        }

        LocalDate today = LocalDate.now();
        UsageLog log = usageLogRepository.findByUserIdAndDate(userId, today)
                .orElseGet(() -> createDailyLog(userId, today));

        if (log.getTokensUsed() >= plan.maxTokensPerDay()) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Daily token limit reached, upgrade your plan");
        }
    }

    @Override
    public UsageTodayResponse getTodayUsage() {

        Long userId = authUtil.getCurrentUserId();
        PlanDto plan = accountClient.getCurrentPlan();

        int used = usageLogRepository.findByUserIdAndDate(userId, LocalDate.now())
                .map(UsageLog::getTokensUsed)
                .orElse(0);

        Integer limit = plan != null ? plan.maxTokensPerDay() : null;

        return new UsageTodayResponse(used, limit);
    }

    private UsageLog createDailyLog(Long userId, LocalDate date) {
        return usageLogRepository.save(UsageLog.builder()
                .userId(userId)
                .date(date)
                .tokensUsed(0)
                .build());
    }
}
