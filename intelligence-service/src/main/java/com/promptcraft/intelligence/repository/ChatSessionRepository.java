package com.promptcraft.intelligence.repository;

import com.promptcraft.intelligence.entity.ChatSession;
import com.promptcraft.intelligence.entity.ChatSessionId;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatSessionRepository extends JpaRepository<ChatSession, ChatSessionId> {
}
