package com.promptcraft.intelligence.service.impl;

import com.promptcraft.common.enums.ChatEventType;
import com.promptcraft.common.enums.MessageRole;
import com.promptcraft.common.security.AuthUtil;
import com.promptcraft.intelligence.client.WorkspaceClient;
import com.promptcraft.intelligence.dto.chat.StreamResponse;
import com.promptcraft.intelligence.entity.ChatEvent;
import com.promptcraft.intelligence.entity.ChatMessage;
import com.promptcraft.intelligence.entity.ChatSession;
import com.promptcraft.intelligence.entity.ChatSessionId;
import com.promptcraft.intelligence.llm.Prompt;
import com.promptcraft.intelligence.llm.advisors.FileTreeContextAdvisor;
import com.promptcraft.intelligence.llm.tools.CodeGenerationTools;
import com.promptcraft.intelligence.llm.tools.LlmResponseParser;
import com.promptcraft.intelligence.repository.ChatEventRepository;
import com.promptcraft.intelligence.repository.ChatMessageRepository;
import com.promptcraft.intelligence.repository.ChatSessionRepository;
import com.promptcraft.intelligence.service.AIGenerationService;
import com.promptcraft.intelligence.service.UsageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.http.HttpHeaders;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

import java.util.List;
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
    private final LlmResponseParser llmResponseParser;
    private final ChatSessionRepository chatSessionRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final ChatEventRepository chatEventRepository;
    private final UsageService usageService;

    @Override
    public Flux<StreamResponse> streamResponse(String message, Long projectId) {

        // Eager checks on the request thread: workspace owns project permissions,
        // account owns the token allowance.
        workspaceClient.getProject(projectId);
        usageService.checkDailyTokensUsage();

        Long userId = authUtil.getCurrentUserId();
        ChatSession chatSession = createChatSessionIfNotExists(projectId, userId);

        log.info("chat.stream.start projectId={} userId={}", projectId, userId);

        String authorization = currentAuthorization();

        Map<String, Object> advisorParams = Map.of(
                "userId", userId,
                "projectId", projectId,
                "authToken", authorization != null ? authorization : ""
        );

        StringBuilder fullResponseBuffer = new StringBuilder();
        AtomicReference<Usage> usageRef = new AtomicReference<>();
        AtomicReference<Long> startTime = new AtomicReference<>(System.currentTimeMillis());
        AtomicReference<Long> firstTokenTime = new AtomicReference<>(0L);

        CodeGenerationTools tools = new CodeGenerationTools(workspaceClient, projectId, authorization);

        return chatClient.prompt()
                .system(Prompt.CODE_GENERATOR_SYSTEM_PROMPT)
                .user(message)
                .tools(tools)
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

                        if (content != null && !content.isEmpty() && firstTokenTime.get() == 0) {
                            firstTokenTime.set(System.currentTimeMillis());
                        }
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
                    long duration = (firstTokenTime.get() - startTime.get()) / 1000;
                    Schedulers.boundedElastic().schedule(() ->
                            finalizeChats(chatSession, message, fullText, duration, usageRef.get(), authorization));
                })
                .doOnError(error -> log.error("chat.stream.error projectId={} message={}",
                        projectId, error.getMessage(), error))
                .doOnCancel(() -> log.warn("chat.stream.cancelled projectId={} userId={}",
                        projectId, userId))
                .map(response -> {
                    if (response.getResults() == null || response.getResults().isEmpty()) {
                        return new StreamResponse("");
                    }
                    String text = response.getResult().getOutput().getText();
                    return new StreamResponse(text != null ? text : "");
                });
    }

    private void finalizeChats(ChatSession chatSession, String userMessage, String fullText,
                               long duration, Usage usage, String authorization) {

        Long projectId = chatSession.getId().getProjectId();

        int promptTokens = usage != null ? usage.getPromptTokens() : 0;
        int completionTokens = usage != null ? usage.getCompletionTokens() : 0;
        if (usage == null) {
            log.warn("No usage metadata received in stream; recording 0 tokens for projectId {}", projectId);
        }

        chatMessageRepository.save(ChatMessage.builder()
                .chatSession(chatSession)
                .role(MessageRole.USER)
                .content(userMessage)
                .tokensUsed(promptTokens)
                .build());

        ChatMessage assistantMessage = chatMessageRepository.save(ChatMessage.builder()
                .chatSession(chatSession)
                .role(MessageRole.ASSISTANT)
                .content(fullText)
                .tokensUsed(completionTokens)
                .build());

        List<ChatEvent> events = llmResponseParser.parseChatEvents(fullText, assistantMessage);
        events.addFirst(ChatEvent.builder()
                .chatMessage(assistantMessage)
                .chatEventType(ChatEventType.THOUGHT)
                .content("Thought for " + duration + "s")
                .sequenceOrder(0)
                .build());

        // Direct write for now: the Kafka saga replaces this in the next phase.
        events.stream()
                .filter(e -> e.getChatEventType() == ChatEventType.FILE_EDIT)
                .forEach(e -> workspaceClient.saveFile(projectId, e.getFilePath(), e.getContent(), authorization));

        chatEventRepository.saveAll(events);

        long fileEdits = events.stream()
                .filter(e -> e.getChatEventType() == ChatEventType.FILE_EDIT)
                .count();

        log.info("chat.stream.finalized projectId={} durationSeconds={} events={} fileEdits={} tokens={}",
                projectId, duration, events.size(), fileEdits,
                usage != null ? usage.getTotalTokens() : 0);

        if (usage != null) {
            usageService.recordTokenUsage(chatSession.getId().getUserId(), usage.getTotalTokens());
        }
    }

    /** Captured on the request thread; stream and scheduler threads have no request context. */
    private String currentAuthorization() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            return attributes.getRequest().getHeader(HttpHeaders.AUTHORIZATION);
        }
        return null;
    }

    private ChatSession createChatSessionIfNotExists(Long projectId, Long userId) {

        ChatSessionId sessionId = new ChatSessionId(projectId, userId);

        return chatSessionRepository.findById(sessionId)
                .orElseGet(() -> chatSessionRepository.save(
                        ChatSession.builder().id(sessionId).build()));
    }
}
