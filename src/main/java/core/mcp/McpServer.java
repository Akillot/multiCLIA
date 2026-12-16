package core.mcp;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.NullNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import core.AppVersion;
import core.app.Action;
import core.app.App;
import core.app.AppRegistry;
import core.app.Param;
import core.commands.ActionRunner;
import core.external.ExternalApp;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class McpServer {

    static final String PROTOCOL_VERSION = "2025-06-18";
    static final String SERVER_NAME = "multiclia";
    static final Set<String> HIDDEN_APPS = Set.of("apps", "ai", "files", "clipboard", "notes");
    private static final ObjectMapper MAPPER = new ObjectMapper();

    record Tool(String name, App app, Action action) {}

    private final AppRegistry registry;
    private final ActionRunner runner;

    public McpServer(AppRegistry registry) {
        this.registry = registry;
        this.runner = new ActionRunner(registry);
    }

    public void serve(InputStream in, OutputStream out) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        String line;
        while ((line = reader.readLine()) != null) {
            if (line.isBlank()) continue;
            Optional<String> answer = handleLine(line);
            if (answer.isPresent()) {
                out.write((answer.get() + "\n").getBytes(StandardCharsets.UTF_8));
                out.flush();
            }
        }
    }

    Optional<String> handleLine(String line) {
        JsonNode request;
        try {
            request = MAPPER.readTree(line);
        } catch (JsonProcessingException e) {
            return Optional.of(write(error(NullNode.getInstance(), -32700, "Parse error")));
        }
        if (request == null || !request.isObject()) {
            return Optional.of(write(error(NullNode.getInstance(), -32600, "Invalid request")));
        }
        return handle(request).map(McpServer::write);
    }

    Optional<JsonNode> handle(JsonNode request) {
        JsonNode id = request.get("id");
        if (id == null) return Optional.empty();

        String method = request.path("method").asText("");
        JsonNode params = request.path("params");
        return Optional.of(switch (method) {
            case "initialize" -> result(id, initialize(params));
            case "ping" -> result(id, MAPPER.createObjectNode());
            case "tools/list" -> result(id, listTools());
            case "tools/call" -> result(id, callTool(params));
            default -> error(id, -32601, "Method not found: " + method);
        });
    }

    private ObjectNode initialize(JsonNode params) {
        ObjectNode result = MAPPER.createObjectNode();
        result.put("protocolVersion", params.path("protocolVersion").asText(PROTOCOL_VERSION));
        result.putObject("capabilities").putObject("tools");
        ObjectNode info = result.putObject("serverInfo");
        info.put("name", SERVER_NAME);
        info.put("version", AppVersion.number());
        return result;
    }

    List<Tool> tools() {
        List<Tool> tools = new ArrayList<>();
        for (App app : registry.all()) {
            if (HIDDEN_APPS.contains(app.id()) || app instanceof ExternalApp) continue;
            for (Action action : app.actions()) {
                if (action.changes()) continue;
                tools.add(new Tool(toolName(app, action), app, action));
            }
        }
        return tools;
    }

    static String toolName(App app, Action action) {
        return (app.id() + "_" + action.name()).replaceAll("[^A-Za-z0-9_-]", "_");
    }

    private ObjectNode listTools() {
        ObjectNode result = MAPPER.createObjectNode();
        ArrayNode list = result.putArray("tools");
        for (Tool tool : tools()) {
            ObjectNode node = list.addObject();
            node.put("name", tool.name());
            node.put("description", tool.app().name() + ": " + tool.action().description());
            node.putObject("annotations").put("readOnlyHint", !tool.action().changes());
            ObjectNode schema = node.putObject("inputSchema");
            schema.put("type", "object");
            ObjectNode properties = schema.putObject("properties");
            ArrayNode required = MAPPER.createArrayNode();
            for (Param param : tool.action().params()) {
                ObjectNode property = properties.putObject(param.name());
                property.put("type", "string");
                property.put("description", param.description());
                if (param.isRequired()) required.add(param.name());
            }
            if (!required.isEmpty()) schema.set("required", required);
        }
        return result;
    }

    private ObjectNode callTool(JsonNode params) {
        String name = params.path("name").asText("");
        Optional<Tool> tool = tools().stream().filter(candidate -> candidate.name().equals(name)).findFirst();
        if (tool.isEmpty()) return toolResult("Unknown tool '" + name + "'", true);

        try {
            return toolResult(runner.run(words(tool.get(), params.path("arguments"))), false);
        } catch (Exception e) {
            String message = e.getMessage() == null ? e.toString() : e.getMessage();
            return toolResult(message, true);
        }
    }

    static List<String> words(Tool tool, JsonNode arguments) {
        Map<String, String> given = new LinkedHashMap<>();
        if (arguments.isObject()) {
            Iterator<Map.Entry<String, JsonNode>> fields = arguments.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> field = fields.next();
                if (!field.getValue().isNull()) given.put(field.getKey(), field.getValue().asText());
            }
        }

        List<String> words = new ArrayList<>();
        words.add(tool.app().id() + "." + tool.action().name());
        String skipped = null;
        for (Param param : tool.action().params()) {
            String value = given.remove(param.name());
            if (value == null) {
                if (skipped == null) skipped = param.name();
                continue;
            }
            if (skipped != null) {
                throw new IllegalArgumentException("Give '" + skipped + "' too when you give '" + param.name() + "'");
            }
            words.add(value);
        }
        if (!given.isEmpty()) {
            throw new IllegalArgumentException("Unknown arguments: " + String.join(", ", given.keySet()));
        }
        return words;
    }

    private static ObjectNode toolResult(String text, boolean isError) {
        ObjectNode result = MAPPER.createObjectNode();
        result.putArray("content").addObject().put("type", "text").put("text", text);
        result.put("isError", isError);
        return result;
    }

    private static ObjectNode result(JsonNode id, JsonNode result) {
        ObjectNode response = MAPPER.createObjectNode();
        response.put("jsonrpc", "2.0");
        response.set("id", id);
        response.set("result", result);
        return response;
    }

    private static ObjectNode error(JsonNode id, int code, String message) {
        ObjectNode response = MAPPER.createObjectNode();
        response.put("jsonrpc", "2.0");
        response.set("id", id);
        ObjectNode error = response.putObject("error");
        error.put("code", code);
        error.put("message", message);
        return response;
    }

    private static String write(JsonNode node) {
        try {
            return MAPPER.writeValueAsString(node);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String clientConfig(String javaPath, String jarPath) {
        ObjectNode root = MAPPER.createObjectNode();
        ObjectNode server = root.putObject("mcpServers").putObject(SERVER_NAME);
        server.put("command", javaPath);
        server.putArray("args").add("-jar").add(jarPath).add("--mcp");
        try {
            return MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(root);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
