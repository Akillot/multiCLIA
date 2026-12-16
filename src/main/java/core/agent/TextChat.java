package core.agent;

import com.fasterxml.jackson.databind.JsonNode;

import java.io.IOException;
import java.util.List;

public final class TextChat {

    @FunctionalInterface
    public interface Model {
        String reply(String prompt) throws IOException;
    }

    private TextChat() {}

    public static Chat of(Model model) {
        return (messages, schema) -> model.reply(prompt(messages, schema));
    }

    static String prompt(List<Chat.Message> messages, JsonNode schema) {
        StringBuilder text = new StringBuilder();
        for (Chat.Message message : messages) {
            if (message.role().equals("system")) text.append(message.content()).append("\n\n");
        }
        text.append("Conversation so far:\n");
        for (Chat.Message message : messages) {
            if (message.role().equals("user")) text.append("\nUser: ").append(message.content()).append('\n');
            if (message.role().equals("assistant")) text.append("\nYou: ").append(message.content()).append('\n');
        }
        text.append("\nReply now with one JSON object only, no other text and no code fence, matching this JSON schema: ")
                .append(schema);
        return text.toString();
    }
}
