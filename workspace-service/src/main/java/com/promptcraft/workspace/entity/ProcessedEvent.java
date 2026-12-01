package com.promptcraft.workspace.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.Instant;

/**
 * Proof that a saga step has already been applied.
 * <p>
 * Kafka delivers at least once, so the same request can arrive twice (consumer
 * restart before the offset commit, or a broker retry). Storing the sagaId makes
 * the second delivery a no-op instead of a second MinIO write.
 */
@Entity
@Table(name = "processed_events")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ProcessedEvent {

    @Id
    String sagaId;

    Long projectId;

    String filePath;

    Instant processedAt;
}
