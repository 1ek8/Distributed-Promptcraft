package com.promptcraft.intelligence.service;

import com.promptcraft.intelligence.dto.chat.ChatResponse;

import java.util.List;

public interface ChatService {
    List<ChatResponse> getProjectChatHistory(Long projectId);
}
