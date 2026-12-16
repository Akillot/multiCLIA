package core.agent;

import com.fasterxml.jackson.databind.JsonNode;

import java.io.IOException;
import java.util.List;

@FunctionalInterface
public interface Chat {

    record Message(String role, String content) {
        public static Message system(String content) { return new Message("system", content); }
        public static Message user(String content) { return new Message("user", content); }
        public static Message assistant(String content) { return new Message("assistant", content); }
    }

    String reply(List<Message> messages, JsonNode schema) throws IOException;
}
