package com.promptcraft.intelligence.mapper;

import com.promptcraft.intelligence.dto.chat.ChatEventResponse;
import com.promptcraft.intelligence.dto.chat.ChatResponse;
import com.promptcraft.intelligence.entity.ChatEvent;
import com.promptcraft.intelligence.entity.ChatMessage;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface ChatMapper {

    List<ChatResponse> fromListOfChatMessage(List<ChatMessage> chatMessageList);

    @Mapping(source = "chatEventType", target = "type")
    ChatEventResponse fromChatEvent(ChatEvent chatEvent);
}
