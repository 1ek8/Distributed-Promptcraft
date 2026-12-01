package com.promptcraft.intelligence.dto.chat;

import com.promptcraft.common.enums.ChatEventStatus;
import com.promptcraft.common.enums.ChatEventType;

public record ChatEventResponse(
        Long id,
        ChatEventType type,
        Integer sequenceOrder,
        String content,
        String filePath,
        String metadata,
        ChatEventStatus status,
        String statusMessage
) {
}
