package com.promptcraft.intelligence.llm.tools;

import com.promptcraft.common.enums.ChatEventType;
import com.promptcraft.intelligence.entity.ChatEvent;
import com.promptcraft.intelligence.entity.ChatMessage;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LlmResponseParserTest {

    private final LlmResponseParser parser = new LlmResponseParser();

    @Test
    void parsesMessageFileAndToolTagsInOrder() {

        ChatMessage parent = ChatMessage.builder().id(1L).build();

        String response = """
                <message phase="start">Planning the change</message>
                <file path="src/App.tsx">export default function App() { return null; }</file>
                <tool args="src/App.tsx">Reading App.tsx</tool>
                """;

        List<ChatEvent> events = parser.parseChatEvents(response, parent);

        assertEquals(3, events.size());

        assertEquals(ChatEventType.MESSAGE, events.get(0).getChatEventType());
        assertEquals(1, events.get(0).getSequenceOrder());

        assertEquals(ChatEventType.FILE_EDIT, events.get(1).getChatEventType());
        assertEquals("src/App.tsx", events.get(1).getFilePath());
        assertEquals(2, events.get(1).getSequenceOrder());

        assertEquals(ChatEventType.TOOL_LOG, events.get(2).getChatEventType());
        assertEquals("src/App.tsx", events.get(2).getMetadata());
    }

    @Test
    void ignoresTextOutsideTags() {
        ChatMessage parent = ChatMessage.builder().id(1L).build();

        List<ChatEvent> events = parser.parseChatEvents("just some prose", parent);

        assertEquals(0, events.size());
    }
}
