package com.promptcraft.common.event;

/**
 * The workspace's answer to a {@link FileStoreRequestEvent}. It closes the saga
 * leg in the producer: intelligence flips the chat event from PENDING to
 * CONFIRMED or FAILED based on this reply.
 * <p>
 * A failure carries a message rather than an exception, because the reply has to
 * survive serialization and remain readable in the UI.
 *
 * @param projectId    echoed back so the reply can be routed and logged without a lookup
 * @param sagaId       the correlation id from the request; the only field the producer trusts
 * @param filePath     echoed for logging and display
 * @param success      true when the file was written (or already had been)
 * @param errorMessage reason for a failure, null on success
 */
public record FileStoreResponseEvent(
        Long projectId,
        String sagaId,
        String filePath,
        boolean success,
        String errorMessage
) {
}
