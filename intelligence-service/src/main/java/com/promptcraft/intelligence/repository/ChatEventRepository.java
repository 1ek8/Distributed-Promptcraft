package com.promptcraft.intelligence.repository;

import com.promptcraft.intelligence.entity.ChatEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ChatEventRepository extends JpaRepository<ChatEvent, Long> {

    /** Saga replies carry only the correlation id, not our row id. */
    Optional<ChatEvent> findBySagaId(String sagaId);
}
