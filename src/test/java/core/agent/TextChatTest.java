package core.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextChatTest {

    @Test
    void conversationBecomesOnePromptThatAsksForJson() throws Exception {
        List<String> prompts = new ArrayList<>();
        Chat chat = TextChat.of(prompt -> {
            prompts.add(prompt);
            return "{}";
        });

        chat.reply(List.of(Chat.Message.system("Rules."), Chat.Message.user("weather?"),
                Chat.Message.assistant("{\"action\":\"network.ip\",\"args\":[]}"), Chat.Message.user("Result: Prague")),
                new ObjectMapper().readTree("{\"type\":\"object\"}"));

        assertEquals("""
                Rules.

                Conversation so far:

                User: weather?

                You: {"action":"network.ip","args":[]}

                User: Result: Prague

                Reply now with one JSON object only, no other text and no code fence, matching this JSON schema: {"type":"object"}""",
                prompts.get(0));
    }

    @Test
    void jsonIsTakenOutOfTextAround() {
        assertEquals("{\"a\":1}", ModelText.jsonObject("Sure!\n```json\n{\"a\":1}\n```"));
        assertEquals("{\"a\":{\"b\":2}}", ModelText.jsonObject("  {\"a\":{\"b\":2}}  "));
        assertEquals("no json", ModelText.jsonObject("no json"));
        assertTrue(ModelText.jsonObject(null).isEmpty());
    }
}
