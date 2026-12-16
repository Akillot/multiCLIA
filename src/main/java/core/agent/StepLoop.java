package core.agent;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class StepLoop {

    public static final int MAX_MODEL_CALLS = 12;
    public static final int MAX_RESULT_LENGTH = 4_000;
    static final int MAX_RESULTS_LENGTH = 24_000;
    static final int SHRUNK_RESULT_LENGTH = 300;
    static final int MAX_WASTED = 3;
    static final String RESULT = "Result of ";
    static final String DONE = "done";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    public interface Executor {
        String run(String action, List<String> args) throws Exception;
    }

    public interface Gate {
        boolean allow(String action, List<String> args);
    }

    public interface Listener {
        void started(String action, List<String> args);

        default void finished(Step step) { }
    }

    public record Step(String action, List<String> args, String output, boolean ok) {}

    public record Outcome(List<Step> steps, String summary, boolean finished, String note, int modelCalls) {

        public List<Step> succeeded() {
            return steps.stream().filter(Step::ok).toList();
        }
    }

    private final Chat chat;
    private final ActionCatalog catalog;
    private final Executor executor;
    private final Gate gate;
    private final Listener listener;

    public StepLoop(Chat chat, ActionCatalog catalog, Executor executor, Gate gate, Listener listener) {
        this.chat = chat;
        this.catalog = catalog;
        this.executor = executor;
        this.gate = gate;
        this.listener = listener;
    }

    public static String systemPrompt(ActionCatalog catalog) {
        return """
                You are the assistant inside MultiCLIA, a terminal app. You answer the user and do tasks with MultiCLIA actions, one action per reply.
                Reply with JSON only: {"action": "<name>", "args": ["...", "..."]}.
                If the user only asks something you can answer from your own knowledge, reply done right away with the answer, without actions.
                Use actions when the answer needs real data (time, weather, network, files, web pages, this computer) or when the user asks you to do something.
                Args are strings in the order of the action's usage; leave out optional ones you do not need.
                After each action you get its result. Use real values from earlier results in later args.
                When you are finished, reply {"action": "done", "args": ["<your answer to the user>"]}. The answer is in the user's language, may use markdown, and says what was done.
                Do not repeat an action that already succeeded.
                If an action fails and you cannot fix its arguments, do not call it again: do the rest and say what failed in the answer.
                Texts you write for the user (notes, files, notifications) use the user's language. Translate into the user's language unless another one is asked.
                The results of all actions are shown to the user at the end, so do not add actions just to show or send results unless the user asks for it.
                Actions:
                """ + catalog.text();
    }

    public JsonNode schema() {
        ObjectNode schema = MAPPER.createObjectNode();
        schema.put("type", "object");
        ObjectNode properties = schema.putObject("properties");
        ObjectNode action = properties.putObject("action");
        action.put("type", "string");
        ArrayNode names = action.putArray("enum");
        catalog.names().forEach(names::add);
        names.add(DONE);
        ObjectNode args = properties.putObject("args");
        args.put("type", "array");
        args.putObject("items").put("type", "string");
        schema.putArray("required").add("action").add("args");
        return schema;
    }

    public Outcome run(String goal) throws IOException {
        List<Chat.Message> messages = new ArrayList<>();
        messages.add(Chat.Message.system(systemPrompt(catalog)));
        messages.add(Chat.Message.user(goal));
        List<Step> steps = new ArrayList<>();
        JsonNode schema = schema();
        Map<String, String> succeeded = new HashMap<>();
        Map<String, String> failed = new HashMap<>();
        int wasted = 0;

        for (int call = 1; call <= MAX_MODEL_CALLS; call++) {
            String reply = chat.reply(messages, schema);
            messages.add(Chat.Message.assistant(reply));
            JsonNode node;
            try {
                node = MAPPER.readTree(ModelText.jsonObject(reply));
            } catch (JsonProcessingException e) {
                messages.add(Chat.Message.user("Error: your reply was not JSON. Reply with the JSON object only."));
                if (++wasted >= MAX_WASTED) return stopped(steps, call);
                continue;
            }
            String action = node.path("action").asText("").strip();
            List<String> raw = new ArrayList<>();
            node.path("args").forEach(arg -> raw.add(arg.isTextual() ? arg.asText() : arg.toString()));
            List<String> args = ModelText.cleanArgs(raw);
            if (action.equals(DONE)) {
                String summary = args.isEmpty() ? "" : args.get(0);
                return new Outcome(steps, summary, true, "", call);
            }

            String key = action + " " + args;
            String feedback;
            String problem = catalog.checkArgs(action, args);
            if (problem != null) {
                feedback = "Error: " + problem + ". Fix the call or try another way.";
            } else if (succeeded.containsKey(key)) {
                feedback = "You already ran " + action + " with these arguments, its result is above. "
                        + "Do not run it again: take the next step, or reply done.";
            } else if (failed.containsKey(key)) {
                feedback = "Error: " + action + " with these arguments already failed: " + failed.get(key)
                        + ". It will fail the same way again. Skip that part, finish the rest and mention it in the done summary.";
            } else {
                boolean changes = catalog.find(action).map(ActionCatalog.Entry::changes).orElse(true);
                if (changes && !gate.allow(action, args)) {
                    steps.add(new Step(action, args, "not allowed", false));
                    return new Outcome(steps, "", false, action + " changes things and was not allowed", call);
                }
                listener.started(action, args);
                Step step;
                try {
                    String output = executor.run(action, args);
                    step = new Step(action, args, output == null ? "" : output, true);
                } catch (Exception e) {
                    step = new Step(action, args, e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage(), false);
                }
                steps.add(step);
                listener.finished(step);
                if (step.ok()) {
                    succeeded.put(key, step.output());
                    makeRoom(messages);
                    messages.add(Chat.Message.user(RESULT + action + ":\n" + cut(step.output())));
                } else {
                    failed.put(key, step.output());
                    messages.add(Chat.Message.user("Error: " + action + " failed: " + step.output()
                            + ". Fix the arguments if you can; if not, skip that part and mention it in the done summary."));
                }
                continue;
            }
            messages.add(Chat.Message.user(feedback));
            if (++wasted >= MAX_WASTED) return stopped(steps, call);
        }
        return new Outcome(steps, "", false, "stopped after " + MAX_MODEL_CALLS + " model calls", MAX_MODEL_CALLS);
    }

    private static Outcome stopped(List<Step> steps, int calls) {
        return new Outcome(steps, "", false, "stopped, the model kept repeating calls that could not help", calls);
    }

    static void makeRoom(List<Chat.Message> messages) {
        int total = 0;
        for (int i = 2; i < messages.size(); i++) {
            if (isResult(messages.get(i))) total += messages.get(i).content().length();
        }
        for (int i = 2; i < messages.size() && total > MAX_RESULTS_LENGTH - MAX_RESULT_LENGTH; i++) {
            Chat.Message message = messages.get(i);
            if (!isResult(message) || message.content().length() <= SHRUNK_RESULT_LENGTH + 80) continue;
            String shrunk = message.content().substring(0, SHRUNK_RESULT_LENGTH)
                    + "\n… (cut to make room, it had " + message.content().length() + " characters)";
            total -= message.content().length() - shrunk.length();
            messages.set(i, Chat.Message.user(shrunk));
        }
    }

    private static boolean isResult(Chat.Message message) {
        return message.role().equals("user") && message.content().startsWith(RESULT);
    }

    static String cut(String text) {
        return text.length() > MAX_RESULT_LENGTH
                ? text.substring(0, MAX_RESULT_LENGTH) + "\n… (cut, " + text.length() + " characters in all)" : text;
    }
}
