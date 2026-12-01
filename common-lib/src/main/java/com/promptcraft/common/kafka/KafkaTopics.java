package com.promptcraft.common.kafka;

/**
 * Topic names shared by producers and consumers. Constants instead of literals
 * so a typo shows up as a compile error rather than a message that never arrives.
 */
public final class KafkaTopics {

    /** intelligence -> workspace: please store this file. */
    public static final String FILE_STORAGE_REQUESTS = "file-storage-request-event";

    /** workspace -> intelligence: here is what happened to it. */
    public static final String FILE_STORE_RESPONSES = "file-store-responses";

    private KafkaTopics() {
    }
}
