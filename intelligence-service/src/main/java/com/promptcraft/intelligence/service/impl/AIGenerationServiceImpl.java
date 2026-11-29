package com.promptcraft.intelligence.service.impl;

import com.promptcraft.common.enums.MessageRole;
import com.promptcraft.common.security.AuthUtil;
import com.promptcraft.intelligence.client.WorkspaceClient;
import com.promptcraft.intelligence.dto.chat.StreamResponse;
import com.promptcraft.intelligence.entity.ChatMessage;
import com.promptcraft.intelligence.entity.ChatSession;
import com.promptcraft.intelligence.entity.ChatSessionId;
import com.promptcraft.intelligence.llm.Prompt;
import com.promptcraft.intelligence.llm.advisors.FileTreeContextAdvisor;
import com.promptcraft.intelligence.repository.ChatMessageRepository;
import com.promptcraft.intelligence.repository.ChatSessionRepository;
import com.promptcraft.intelligence.service.AIGenerationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

@Service
@Slf4j
@RequiredArgsConstructor
public class AIGenerationServiceImpl implements AIGenerationService {

    private final ChatClient chatClient;
    private final AuthUtil authUtil;
    private final WorkspaceClient workspaceClient;
    private final FileTreeContextAdvisor fileTreeContextAdvisor;
    private final ChatSessionRepository chatSessionRepository;
    private final ChatMessageRepository chatMessageRepository;

    @Override
    public Flux<StreamResponse> streamResponse(String message, Long projectId) {

        // Eager authorization on the request thread: workspace owns project permissions.
        workspaceClient.getProject(projectId);

        Long userId = authUtil.getCurrentUserId();
        ChatSession chatSession = createChatSessionIfNotExists(projectId, userId);

        Map<String, Object> advisorParams = Map.of(
                "userId", userId,
                "projectId", projectId
        );

        StringBuilder fullResponseBuffer = new StringBuilder();
        AtomicReference<Usage> usageRef = new AtomicReference<>();

        return chatClient.prompt()
                .system(Prompt.CODE_GENERATOR_SYSTEM_PROMPT)
                .user(message)
                .advisors(spec -> {
                    spec.params(advisorParams);
                    spec.advisors(fileTreeContextAdvisor);
                })
                .stream()
                .chatResponse()
                .doOnNext(response -> {
                    // The final chunk of a stream with usage enabled carries no choices.
                    if (response.getResults() != null && !response.getResults().isEmpty()) {
                        String content = response.getResult().getOutput().getText();
                        if (response.getMetadata().getUsage() != null) {
                            usageRef.set(response.getMetadata().getUsage());
                        }
                        if (content != null) {
                            fullResponseBuffer.append(content);
                        }
                    }
                })
                .doOnComplete(() -> {
                    String fullText = fullResponseBuffer.toString();
                    Schedulers.boundedElastic().schedule(() ->
                            finalizeChats(chatSession, message, fullText, usageRef.get()));
                })
                .doOnError(error -> log.error("Error during streaming for projectId {}: {}",
                        projectId, error.getMessage(), error))
                .map(response -> {
                    if (response.getResults() == null || response.getResults().isEmpty()) {
                        return new StreamResponse("");
                    }
                    String text = response.getResult().getOutput().getText();
                    return new StreamResponse(text != null ? text : "");
                });
    }

    private void finalizeChats(ChatSession chatSession, String userMessage, String fullText, Usage usage) {

        int promptTokens = usage != null ? usage.getPromptTokens() : 0;
        int completionTokens = usage != null ? usage.getCompletionTokens() : 0;

        chatMessageRepository.save(ChatMessage.builder()
                .chatSession(chatSession)
                .role(MessageRole.USER)
                .content(userMessage)
                .tokensUsed(promptTokens)
                .build());

        chatMessageRepository.save(ChatMessage.builder()
                .chatSession(chatSession)
                .role(MessageRole.ASSISTANT)
                .content(fullText)
                .tokensUsed(completionTokens)
                .build());
    }

    private ChatSession createChatSessionIfNotExists(Long projectId, Long userId) {

        ChatSessionId sessionId = new ChatSessionId(projectId, userId);

        return chatSessionRepository.findById(sessionId)
                .orElseGet(() -> chatSessionRepository.save(
                        ChatSession.builder().id(sessionId).build()));
    }
}
