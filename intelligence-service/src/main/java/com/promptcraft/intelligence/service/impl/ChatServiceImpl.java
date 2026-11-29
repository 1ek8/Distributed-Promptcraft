package com.promptcraft.intelligence.service.impl;

import com.promptcraft.common.security.AuthUtil;
import com.promptcraft.intelligence.dto.chat.ChatResponse;
import com.promptcraft.intelligence.entity.ChatSessionId;
import com.promptcraft.intelligence.mapper.ChatMapper;
import com.promptcraft.intelligence.repository.ChatMessageRepository;
import com.promptcraft.intelligence.repository.ChatSessionRepository;
import com.promptcraft.intelligence.service.ChatService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
public class ChatServiceImpl implements ChatService {

    ChatMessageRepository chatMessageRepository;
    ChatSessionRepository chatSessionRepository;
    AuthUtil authUtil;
    ChatMapper chatMapper;

    @Override
    public List<ChatResponse> getProjectChatHistory(Long projectId) {
        Long userId = authUtil.getCurrentUserId();

        return chatSessionRepository.findById(new ChatSessionId(projectId, userId))
                .map(session -> chatMapper.fromListOfChatMessage(
                        chatMessageRepository.findByChatSession(session)))
                .orElseGet(List::of);
    }
}
