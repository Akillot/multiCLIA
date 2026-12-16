package core.agent;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.List;

public final class PlanFormat {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private PlanFormat() {}

    public static JsonNode schema(List<String> actionNames) {
        ObjectNode schema = MAPPER.createObjectNode();
        schema.put("type", "object");
        ObjectNode steps = schema.putObject("properties").putObject("steps");
        steps.put("type", "array");
        ObjectNode step = steps.putObject("items");
        step.put("type", "object");
        ObjectNode properties = step.putObject("properties");
        ObjectNode action = properties.putObject("action");
        action.put("type", "string");
        ArrayNode names = action.putArray("enum");
        actionNames.forEach(names::add);
        names.add(Plan.ASK);
        ObjectNode args = properties.putObject("args");
        args.put("type", "array");
        args.putObject("items").put("type", "string");
        properties.putObject("as").put("type", "string");
        properties.putObject("when").put("type", "string");
        step.putArray("required").add("action").add("args").add("as");
        schema.putArray("required").add("steps");
        return schema;
    }

    public static Plan parse(String json) {
        JsonNode root;
        try {
            root = MAPPER.readTree(json);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("The plan is not JSON");
        }
        if (root == null || !root.path("steps").isArray()) throw new IllegalArgumentException("The plan has no \"steps\" list");
        List<Plan.Step> steps = new ArrayList<>();
        for (JsonNode node : root.path("steps")) {
            List<String> args = new ArrayList<>();
            node.path("args").forEach(arg -> args.add(arg.isTextual() ? arg.asText() : arg.toString()));
            steps.add(new Plan.Step(node.path("action").asText("").strip(), ModelText.cleanArgs(args),
                    ModelText.clean(node.path("as").asText("")), ModelText.clean(node.path("when").asText(""))));
        }
        return new Plan(steps);
    }
}
