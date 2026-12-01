package com.promptcraft.common.event;

/**
 * A file write requested by the chat, delivered to the service that owns storage.
 * <p>
 * The record is the contract between intelligence (producer) and workspace
 * (consumer). Both services deserialize the same shape, so a field may only be
 * added or removed here, never in one service alone.
 *
 * @param projectId the project the file belongs to; also used as the Kafka key so
 *                  all writes for one project stay on one partition and in order
 * @param sagaId    correlation id for this write; the consumer stores it to make
 *                  duplicate deliveries harmless
 * @param filePath  project-relative path, e.g. {@code src/App.tsx}
 * @param content   the full new file body
 * @param userId    the user whose chat produced the write (for auditing)
 */
public record FileStoreRequestEvent(
        Long projectId,
        String sagaId,
        String filePath,
        String content,
        Long userId
) {
}
