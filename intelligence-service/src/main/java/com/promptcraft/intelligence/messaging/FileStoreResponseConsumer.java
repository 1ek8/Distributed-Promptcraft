package com.promptcraft.intelligence.messaging;

import com.promptcraft.common.enums.ChatEventStatus;
import com.promptcraft.common.event.FileStoreResponseEvent;
import com.promptcraft.common.kafka.KafkaTopics;
import com.promptcraft.intelligence.entity.ChatEvent;
import com.promptcraft.intelligence.repository.ChatEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * The closing leg of the file-write saga: workspace reports what happened, and
 * the chat event moves from PENDING to a final state.
 * <p>
 * The reply is the only thing that decides the status, which keeps intelligence
 * from having to poll or assume success.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class FileStoreResponseConsumer {

    private final ChatEventRepository chatEventRepository;

    @KafkaListener(topics = KafkaTopics.FILE_STORE_RESPONSES)
    public void onFileStoreResponse(FileStoreResponseEvent response) {

        chatEventRepository.findBySagaId(response.sagaId()).ifPresentOrElse(
                event -> apply(response, event),
                () -> log.warn("file.store.response-unknown-saga sagaId={} projectId={} path={}",
                        response.sagaId(), response.projectId(), response.filePath()));
    }

    /**
     * Replies can arrive twice (at-least-once delivery), and the workspace may
     * answer again after a redelivery. Only the first reply counts: once the
     * event left PENDING, later ones are ignored.
     */
    private void apply(FileStoreResponseEvent response, ChatEvent event) {

        if (event.getStatus() != ChatEventStatus.PENDING) {
            log.info("file.store.response-ignored sagaId={} status={}",
                    response.sagaId(), event.getStatus());
            return;
        }

        event.setStatus(response.success() ? ChatEventStatus.CONFIRMED : ChatEventStatus.FAILED);
        event.setStatusMessage(response.success()
                ? null
                : response.errorMessage() != null ? response.errorMessage() : "File write failed");
        chatEventRepository.save(event);

        log.info("file.store.confirmed sagaId={} projectId={} path={} status={}",
                response.sagaId(), response.projectId(), response.filePath(), event.getStatus());
    }
}
