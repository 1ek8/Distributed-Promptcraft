package com.promptcraft.account.controller;

import com.promptcraft.account.mapper.UserMapper;
import com.promptcraft.account.repository.UserRepository;
import com.promptcraft.account.service.SubscriptionService;
import com.promptcraft.common.dto.PlanDto;
import com.promptcraft.common.dto.UserDto;
import com.promptcraft.common.error.exceptions.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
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
    private final UserRepository userRepository;
    private final UserMapper userMapper;

    @GetMapping("/billing/current-plan")
    public PlanDto getCurrentPlan() {
        return subscriptionService.getCurrentSubscribedPlanByUser();
    }

    @GetMapping("/users/{id}")
    public UserDto getUserById(@PathVariable Long id) {
        return userRepository.findById(id)
                .map(userMapper::toUserDto)
                .orElseThrow(() -> new ResourceNotFoundException("User", id.toString()));
    }

    @GetMapping("/users/by-username")
    public UserDto getUserByUsername(@RequestParam String username) {
        return userRepository.findByUsername(username)
                .map(userMapper::toUserDto)
                .orElseThrow(() -> new ResourceNotFoundException("User", username));
    }
}
