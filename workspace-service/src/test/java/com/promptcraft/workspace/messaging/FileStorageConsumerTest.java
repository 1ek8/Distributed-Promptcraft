package com.promptcraft.workspace.messaging;

import com.promptcraft.common.event.FileStoreRequestEvent;
import com.promptcraft.common.event.FileStoreResponseEvent;
import com.promptcraft.common.kafka.KafkaTopics;
import com.promptcraft.workspace.repository.ProcessedEventRepository;
import com.promptcraft.workspace.service.ProjectFileService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;

import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class FileStorageConsumerTest {

    private ProjectFileService projectFileService;
    private ProcessedEventRepository processedEventRepository;
    private KafkaTemplate<String, FileStoreResponseEvent> kafkaTemplate;
    private FileStorageConsumer consumer;

    private final FileStoreRequestEvent request =
            new FileStoreRequestEvent(6L, "saga-1", "src/App.tsx", "export default 1;", 2L);

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        projectFileService = mock(ProjectFileService.class);
        processedEventRepository = mock(ProcessedEventRepository.class);
        kafkaTemplate = mock(KafkaTemplate.class);
        consumer = new FileStorageConsumer(projectFileService, processedEventRepository, kafkaTemplate);

        when(kafkaTemplate.send(anyString(), anyString(), any()))
                .thenReturn(CompletableFuture.completedFuture(null));
    }

    @Test
    void writesTheFileAndConfirms() {

        when(processedEventRepository.existsById("saga-1")).thenReturn(false);

        consumer.onFileStoreRequest(request);

        verify(projectFileService).saveFile(6L, "src/App.tsx", "export default 1;");
        verify(processedEventRepository).save(argThat(e -> "saga-1".equals(e.getSagaId())));

        FileStoreResponseEvent response = capturedResponse();
        assertTrue(response.success());
        assertEquals("saga-1", response.sagaId());
    }

    @Test
    void duplicateDeliveryDoesNotWriteTwiceButStillConfirms() {

        when(processedEventRepository.existsById("saga-1")).thenReturn(true);

        consumer.onFileStoreRequest(request);

        verify(projectFileService, never()).saveFile(anyLong(), anyString(), anyString());
        verify(processedEventRepository, never()).save(any());

        // The producer still needs an answer on a replay, otherwise its event
        // would stay PENDING despite the file having been written already.
        assertTrue(capturedResponse().success());
    }

    @Test
    void failedWriteIsReportedAndNotMarkedProcessed() {

        when(processedEventRepository.existsById("saga-1")).thenReturn(false);
        doThrow(new RuntimeException("minio down"))
                .when(projectFileService).saveFile(anyLong(), anyString(), anyString());

        consumer.onFileStoreRequest(request);

        // Not recorded, so the message can still succeed if it is replayed.
        verify(processedEventRepository, never()).save(any());

        FileStoreResponseEvent response = capturedResponse();
        assertFalse(response.success());
        assertEquals("minio down", response.errorMessage());
    }

    private FileStoreResponseEvent capturedResponse() {
        ArgumentCaptor<FileStoreResponseEvent> captor =
                ArgumentCaptor.forClass(FileStoreResponseEvent.class);
        verify(kafkaTemplate).send(eq(KafkaTopics.FILE_STORE_RESPONSES), eq("6"), captor.capture());
        return captor.getValue();
    }
}
