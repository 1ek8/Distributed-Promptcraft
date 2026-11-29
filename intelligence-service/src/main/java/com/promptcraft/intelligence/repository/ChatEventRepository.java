package com.promptcraft.intelligence.repository;

import com.promptcraft.intelligence.entity.ChatEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatEventRepository extends JpaRepository<ChatEvent, Long> {
}
