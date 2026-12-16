package tools.ai;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class Chat {

    static final int MAX_PROMPT_LENGTH = 24_000;
    static final int MAX_TURNS = 50;

    record Turn(String question, String answer) {}

    private final List<Turn> turns = new ArrayList<>();

    public String ask(ChatModel model, String question) throws IOException {
        String answer = model.reply(prompt(question));
        turns.add(new Turn(question, answer));
        while (turns.size() > MAX_TURNS) turns.remove(0);
        return answer;
    }

    public void clear() {
        turns.clear();
    }

    int turnCount() {
        return turns.size();
    }

    public boolean isEmpty() {
        return turns.isEmpty();
    }

    String prompt(String question) {
        for (int from = 0; from < turns.size(); from++) {
            String prompt = render(turns.subList(from, turns.size()), question);
            if (prompt.length() <= MAX_PROMPT_LENGTH) return prompt;
        }
        return question;
    }

    static String render(List<Turn> earlier, String question) {
        if (earlier.isEmpty()) return question;

        StringBuilder prompt = new StringBuilder("This is a conversation. The earlier messages are:\n\n");
        for (Turn turn : earlier) {
            prompt.append("User: ").append(turn.question()).append("\n\n")
                    .append("Assistant: ").append(turn.answer()).append("\n\n");
        }
        return prompt.append("Reply to the user's latest message:\n\n").append(question).toString();
    }
}
