package com.promptcraft.workspace.messaging;

import com.promptcraft.common.event.FileStoreRequestEvent;
import com.promptcraft.common.event.FileStoreResponseEvent;
import com.promptcraft.common.kafka.KafkaTopics;
import com.promptcraft.workspace.entity.ProcessedEvent;
import com.promptcraft.workspace.repository.ProcessedEventRepository;
import com.promptcraft.workspace.service.ProjectFileService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * The second leg of the file-write saga: intelligence asks for a file to be
 * stored, this class stores it and answers on the response topic.
 * <p>
 * It deliberately does not throw on a failed write. A failure is a business
 * result that the producer needs to see, not a reason to replay the message
 * until the end of time.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class FileStorageConsumer {

    private final ProjectFileService projectFileService;
    private final ProcessedEventRepository processedEventRepository;
    private final KafkaTemplate<String, FileStoreResponseEvent> kafkaTemplate;

    @KafkaListener(topics = KafkaTopics.FILE_STORAGE_REQUESTS)
    public void onFileStoreRequest(FileStoreRequestEvent request) {

        log.info("file.store.received sagaId={} projectId={} path={}",
                request.sagaId(), request.projectId(), request.filePath());

        // At-least-once delivery: a replay must not write the file again, but the
        // producer still needs an answer, so the duplicate is confirmed again.
        if (processedEventRepository.existsById(request.sagaId())) {
            log.info("file.store.duplicate sagaId={} projectId={} path={}",
                    request.sagaId(), request.projectId(), request.filePath());
            respond(request, true, null);
            return;
        }

        try {
            projectFileService.saveFile(request.projectId(), request.filePath(), request.content());

            // Saved only after the write succeeds, so a failure leaves the message
            // replayable instead of marking it done.
            processedEventRepository.save(ProcessedEvent.builder()
                    .sagaId(request.sagaId())
                    .projectId(request.projectId())
                    .filePath(request.filePath())
                    .processedAt(Instant.now())
                    .build());

            respond(request, true, null);

        } catch (RuntimeException e) {
            log.error("file.store.failed sagaId={} projectId={} path={}",
                    request.sagaId(), request.projectId(), request.filePath(), e);
            respond(request, false, e.getMessage());
        }
    }

    /**
     * The project id is the key, matching the request topic, so replies for one
     * project stay ordered.
     * <p>
     * A failure to publish is allowed to propagate: the offset is then not
     * committed and the request is redelivered. The duplicate branch above turns
     * that replay into another reply instead of another file write.
     */
    private void respond(FileStoreRequestEvent request, boolean success, String errorMessage) {

        FileStoreResponseEvent response = new FileStoreResponseEvent(
                request.projectId(),
                request.sagaId(),
                request.filePath(),
                success,
                errorMessage);

        kafkaTemplate.send(KafkaTopics.FILE_STORE_RESPONSES, String.valueOf(request.projectId()), response)
                .whenComplete((result, error) -> {
                    if (error != null) {
                        log.error("file.store.response-failed sagaId={} success={}",
                                request.sagaId(), success, error);
                    }
                });

        log.info("file.store.responded sagaId={} projectId={} success={}",
                request.sagaId(), request.projectId(), success);
    }
}
