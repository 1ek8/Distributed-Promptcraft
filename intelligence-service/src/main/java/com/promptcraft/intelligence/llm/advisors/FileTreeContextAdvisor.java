package com.promptcraft.intelligence.llm.advisors;

import com.promptcraft.common.dto.FileNode;
import com.promptcraft.intelligence.client.WorkspaceClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class FileTreeContextAdvisor implements StreamAdvisor {

    private final WorkspaceClient workspaceClient;

    @Override
    public Flux<ChatClientResponse> adviseStream(ChatClientRequest request, StreamAdvisorChain chain) {

        Map<String, Object> context = request.context();
        Long projectId = Long.parseLong(context.getOrDefault("projectId", 0).toString());
        Object token = context.get("authToken");
        String authorization = token != null ? token.toString() : null;

        return chain.nextStream(augmentRequestWithFileTree(request, projectId, authorization));
    }

    private ChatClientRequest augmentRequestWithFileTree(ChatClientRequest request, Long projectId, String authorization) {

        List<Message> incoming = request.prompt().getInstructions();

        Message systemMessage = incoming.stream()
                .filter(m -> m.getMessageType() == MessageType.SYSTEM)
                .findFirst()
                .orElse(null);

        List<Message> userMessages = incoming.stream()
                .filter(m -> m.getMessageType() != MessageType.SYSTEM)
                .toList();

        List<Message> all = new ArrayList<>();
        if (systemMessage != null) {
            all.add(systemMessage);
        }

        List<FileNode> fileTree = workspaceClient.getFileTree(projectId, authorization).files();
        all.add(new SystemMessage("\n\n ----- FILE TREE ------\n\n" + fileTree));

        all.addAll(userMessages);

        return request.mutate()
                .prompt(new Prompt(all, request.prompt().getOptions()))
                .build();
    }

    @Override
    public String getName() {
        return "fileTreeContextAdvisor";
    }

    @Override
    public int getOrder() {
        return 0;
    }
}
