package com.promptcraft.intelligence.messaging;

import com.promptcraft.common.enums.ChatEventStatus;
import com.promptcraft.common.event.FileStoreResponseEvent;
import com.promptcraft.intelligence.entity.ChatEvent;
import com.promptcraft.intelligence.repository.ChatEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class FileStoreResponseConsumerTest {

    private ChatEventRepository chatEventRepository;
    private FileStoreResponseConsumer consumer;

    @BeforeEach
    void setUp() {
        chatEventRepository = mock(ChatEventRepository.class);
        consumer = new FileStoreResponseConsumer(chatEventRepository);
    }

    @Test
    void pendingEventBecomesConfirmed() {

        ChatEvent event = ChatEvent.builder().id(1L).status(ChatEventStatus.PENDING).build();
        when(chatEventRepository.findBySagaId("saga-1")).thenReturn(Optional.of(event));

        consumer.onFileStoreResponse(
                new FileStoreResponseEvent(6L, "saga-1", "src/App.tsx", true, null));

        assertEquals(ChatEventStatus.CONFIRMED, event.getStatus());
        verify(chatEventRepository).save(event);
    }

    @Test
    void pendingEventBecomesFailedWithTheReason() {

        ChatEvent event = ChatEvent.builder().id(1L).status(ChatEventStatus.PENDING).build();
        when(chatEventRepository.findBySagaId("saga-1")).thenReturn(Optional.of(event));

        consumer.onFileStoreResponse(
                new FileStoreResponseEvent(6L, "saga-1", "src/App.tsx", false, "minio down"));

        assertEquals(ChatEventStatus.FAILED, event.getStatus());
        assertEquals("minio down", event.getStatusMessage());
    }

    @Test
    void secondReplyIsIgnored() {

        ChatEvent event = ChatEvent.builder().id(1L).status(ChatEventStatus.CONFIRMED).build();
        when(chatEventRepository.findBySagaId("saga-1")).thenReturn(Optional.of(event));

        consumer.onFileStoreResponse(
                new FileStoreResponseEvent(6L, "saga-1", "src/App.tsx", false, "late failure"));

        // Once settled, a late or duplicate reply must not flip the status.
        assertEquals(ChatEventStatus.CONFIRMED, event.getStatus());
        verify(chatEventRepository, never()).save(any());
    }
}
