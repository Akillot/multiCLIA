package tools.ai;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChatTest {

    private static final class RecordingModel implements ChatModel {
        final List<String> prompts = new ArrayList<>();

        @Override public String name() { return "rec"; }

        @Override
        public String reply(String prompt) {
            prompts.add(prompt);
            return "answer " + prompts.size();
        }
    }

    @Test
    void firstQuestionIsSentAsItIs() throws Exception {
        RecordingModel model = new RecordingModel();

        String answer = new Chat().ask(model, "hello");

        assertEquals("answer 1", answer);
        assertEquals(List.of("hello"), model.prompts);
    }

    @Test
    void laterQuestionsCarryTheConversation() throws Exception {
        RecordingModel model = new RecordingModel();
        Chat chat = new Chat();

        chat.ask(model, "my name is Ann");
        chat.ask(model, "what is my name?");

        String prompt = model.prompts.get(1);
        assertTrue(prompt.contains("User: my name is Ann"), prompt);
        assertTrue(prompt.contains("Assistant: answer 1"), prompt);
        assertTrue(prompt.endsWith("what is my name?"), prompt);
    }

    @Test
    void clearStartsOver() throws Exception {
        RecordingModel model = new RecordingModel();
        Chat chat = new Chat();
        chat.ask(model, "one");

        chat.clear();
        chat.ask(model, "two");

        assertTrue(chat.isEmpty() == false);
        assertEquals("two", model.prompts.get(1));
    }

    @Test
    void failedAnswerIsNotRemembered() throws Exception {
        Chat chat = new Chat();
        ChatModel broken = new ChatModel() {
            @Override public String name() { return "broken"; }
            @Override public String reply(String prompt) throws java.io.IOException { throw new java.io.IOException("down"); }
        };

        try {
            chat.ask(broken, "hi");
        } catch (java.io.IOException expected) {
        }

        assertTrue(chat.isEmpty());
    }

    @Test
    void oldestTurnsAreDroppedWhenThePromptGetsTooLong() throws Exception {
        RecordingModel model = new RecordingModel();
        Chat chat = new Chat();
        String big = "x".repeat(Chat.MAX_PROMPT_LENGTH / 3);
        chat.ask(model, "first " + big);
        chat.ask(model, "second " + big);
        chat.ask(model, "third " + big);

        String prompt = chat.prompt("next");

        assertTrue(prompt.length() <= Chat.MAX_PROMPT_LENGTH, "length " + prompt.length());
        assertFalse(prompt.contains("first "));
        assertTrue(prompt.contains("third "));
    }

    @Test
    void hugeQuestionAloneIsStillSent() {
        Chat chat = new Chat();
        String huge = "y".repeat(Chat.MAX_PROMPT_LENGTH + 10);

        assertEquals(huge, chat.prompt(huge));
    }

    @Test
    void keepsOnlyTheLastTurns() throws Exception {
        Chat chat = new Chat();
        ChatModel model = new ChatModel() {
            @Override public String name() { return "m"; }
            @Override public String reply(String prompt) { return "a"; }
        };

        for (int i = 0; i < Chat.MAX_TURNS + 5; i++) chat.ask(model, "q" + i);

        assertEquals(Chat.MAX_TURNS, chat.turnCount());
    }
}
