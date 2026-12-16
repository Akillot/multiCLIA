package eval;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import tools.ai.ChatEndpoint.Message;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

final class ReactRunner implements Runner {

    static final int MAX_MODEL_CALLS = 10;
    static final String DONE = "done";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final Model model;
    private final Catalog catalog;

    ReactRunner(Model model, Catalog catalog) {
        this.model = model;
        this.catalog = catalog;
    }

    @Override
    public String name() {
        return "A-react";
    }

    static String systemPrompt(Catalog catalog) {
        return """
                You complete the user's task with MultiCLIA actions, calling one action per reply.
                Reply with JSON only: {"action": "<name>", "args": ["...", "..."]}.
                Args are strings in the order of the action's usage; leave out optional ones you do not need.
                After each action you get its result. Use real values from earlier results in later args.
                When the whole task is done, reply {"action": "done", "args": ["<one-line summary>"]}.
                Do not repeat an action that already succeeded.
                Actions:
                """ + catalog.text();
    }

    JsonNode schema() {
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

    @Override
    public Result run(EvalTask task) throws IOException {
        List<Message> messages = new ArrayList<>();
        messages.add(Message.system(systemPrompt(catalog)));
        messages.add(Message.user(task.goal()));
        List<EvalTask.Call> calls = new ArrayList<>();
        JsonNode schema = schema();
        List<String> transcript = new ArrayList<>();

        for (int turn = 1; turn <= MAX_MODEL_CALLS; turn++) {
            String reply = model.reply(messages, schema);
            transcript.add("model: " + reply);
            messages.add(Message.assistant(reply));
            JsonNode node;
            try {
                node = MAPPER.readTree(reply);
            } catch (JsonProcessingException e) {
                messages.add(Message.user("Error: your reply was not JSON. Reply with the JSON object only."));
                continue;
            }
            String action = node.path("action").asText("");
            List<String> args = new ArrayList<>();
            node.path("args").forEach(arg -> args.add(arg.asText()));
            while (!args.isEmpty() && args.get(args.size() - 1).isBlank()) args.remove(args.size() - 1);
            if (action.equals(DONE)) return new Result(calls, turn, "done", transcript);

            String problem = catalog.checkArgs(action, args);
            if (problem != null) {
                messages.add(Message.user("Error: " + problem + ". Fix the call."));
                transcript.add("error: " + problem);
                continue;
            }
            EvalTask.Call call = new EvalTask.Call(action, List.copyOf(args));
            calls.add(call);
            messages.add(Message.user("Result of " + action + ":\n" + task.output(call)));
        }
        return new Result(calls, MAX_MODEL_CALLS, "stopped after " + MAX_MODEL_CALLS + " model calls", transcript);
    }
}
