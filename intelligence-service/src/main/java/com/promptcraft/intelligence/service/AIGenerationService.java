package com.promptcraft.intelligence.service;

import com.promptcraft.intelligence.dto.chat.StreamResponse;
import reactor.core.publisher.Flux;

public interface AIGenerationService {
    Flux<StreamResponse> streamResponse(String message, Long projectId);
}
