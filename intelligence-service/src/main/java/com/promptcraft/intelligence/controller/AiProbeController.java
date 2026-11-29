package com.promptcraft.intelligence.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Tiny internal endpoint to prove the model wiring works without running a full chat stream.
 */
@RestController
@RequestMapping("/internal/v1/ai")
@RequiredArgsConstructor
public class AiProbeController {

    private final ChatClient chatClient;

    @GetMapping("/ping")
    public Map<String, String> ping() {
        String reply = chatClient.prompt()
                .user("Reply with exactly: OK")
                .call()
                .content();
        return Map.of("reply", reply == null ? "" : reply.trim());
    }
}
