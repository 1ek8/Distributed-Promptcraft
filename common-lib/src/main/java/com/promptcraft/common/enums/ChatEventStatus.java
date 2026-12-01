package com.promptcraft.common.enums;

/**
 * Lifecycle of a chat event that has a side effect outside intelligence.
 * <p>
 * Only file edits use it today: they are persisted as PENDING when the model's
 * answer is saved, and move to CONFIRMED or FAILED when the workspace replies.
 * Message-like events have no status because nothing external has to happen.
 */
public enum ChatEventStatus {
    PENDING,
    CONFIRMED,
    FAILED
}
