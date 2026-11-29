package com.promptcraft.intelligence.dto.chat;

public record ChatRequest(
        String message,
        Long projectId
) {
}
