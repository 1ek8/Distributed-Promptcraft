package com.promptcraft.intelligence.entity;

import com.promptcraft.common.enums.ChatEventStatus;
import com.promptcraft.common.enums.ChatEventType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Entity
@Table(name = "chat_events")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ChatEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(nullable = false)
    ChatMessage chatMessage;

    @Column(nullable = false)
    Integer sequenceOrder;

    @Column(columnDefinition = "text")
    String content;

    String filePath;

    @Enumerated(EnumType.STRING)
    ChatEventType chatEventType;

    @Column(columnDefinition = "text")
    String metadata;

    /**
     * Correlation id for the file-write saga. Set only on FILE_EDIT events, the
     * ones whose side effect happens in another service.
     */
    @Column(unique = true)
    String sagaId;

    /**
     * PENDING until the workspace answers, then CONFIRMED or FAILED. Null on
     * events that have no side effect outside this service.
     */
    @Enumerated(EnumType.STRING)
    ChatEventStatus status;

    /** Why a file write failed, kept for the UI and for debugging. */
    @Column(columnDefinition = "text")
    String statusMessage;
}
