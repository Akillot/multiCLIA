package core.external;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class FakeMcpServer {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final PrintStream OUT = new PrintStream(System.out, true, StandardCharsets.UTF_8);

    private FakeMcpServer() {}

    static List<String> command(String... modes) {
        String classPath = Stream.of(FakeMcpServer.class, ObjectMapper.class,
                        com.fasterxml.jackson.core.JsonFactory.class,
                        com.fasterxml.jackson.annotation.JsonProperty.class)
                .map(FakeMcpServer::location)
                .distinct()
                .collect(Collectors.joining(File.pathSeparator));
        List<String> command = new ArrayList<>(List.of(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp", classPath, FakeMcpServer.class.getName()));
        command.addAll(List.of(modes));
        return command;
    }

    static Path install(Path home, String id, String... modes) throws IOException {
        Path folder = Files.createDirectories(home.resolve("apps").resolve(id));
        ObjectNode manifest = MAPPER.createObjectNode();
        manifest.put("id", id).put("name", "Fake").put("version", "1.2.3").put("description", "Test app");
        manifest.set("command", MAPPER.valueToTree(command(modes)));
        Files.writeString(folder.resolve(AppManifest.FILE_NAME), MAPPER.writeValueAsString(manifest));
        return folder;
    }

    private static String location(Class<?> type) {
        try {
            return Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    public static void main(String[] args) throws Exception {
        List<String> modes = List.of(args);
        if (modes.contains("crash")) {
            System.err.println("boom: config not found");
            System.exit(3);
        }

        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        for (String line = in.readLine(); line != null; line = in.readLine()) {
            JsonNode request = MAPPER.readTree(line);
            if (!request.has("id") || !request.has("method")) continue;

            ObjectNode response = MAPPER.createObjectNode();
            response.put("jsonrpc", "2.0");
            response.set("id", request.get("id"));
            JsonNode params = request.path("params");
            switch (request.path("method").asText()) {
                case "initialize" -> {
                    OUT.println("debug line that is not JSON");
                    OUT.println("{\"jsonrpc\":\"2.0\",\"id\":\"s1\",\"method\":\"ping\"}");
                    if (modes.contains("silent")) continue;
                    response.putObject("result").put("protocolVersion", "2025-06-18");
                }
                case "tools/list" -> response.set("result", tools(params));
                case "tools/call" -> response.set("result", call(params));
                default -> response.putObject("error").put("code", -32601).put("message", "nope");
            }
            OUT.println(MAPPER.writeValueAsString(response));
        }
    }

    private static JsonNode tools(JsonNode params) throws IOException {
        if (!params.has("cursor")) {
            return MAPPER.readTree("""
                    {"nextCursor":"2","tools":[{"name":"echo","description":"Echo\\u001b[31m arguments",
                    "inputSchema":{"type":"object","properties":{
                    "note":{"type":"string","description":"Optional note"},
                    "count":{"type":"integer","description":"How many"}},"required":["count"]}}]}""");
        }
        return MAPPER.readTree("""
                {"tools":[{"name":"fail","inputSchema":{}},{"name":"die","inputSchema":{}},
                {"name":"env","inputSchema":{},"annotations":{"readOnlyHint":true}},{"name":"bad name","inputSchema":{}},{"name":"ECHO","inputSchema":{}}]}""");
    }

    private static JsonNode call(JsonNode params) {
        ObjectNode result = MAPPER.createObjectNode();
        String text = switch (params.path("name").asText()) {
            case "echo" -> "\u001b[2J" + params.path("arguments") + " привет";
            case "env" -> String.join(",", System.getenv().keySet());
            case "die" -> {
                System.err.println("fatal error");
                System.exit(1);
                yield "";
            }
            default -> {
                result.put("isError", true);
                yield "it failed";
            }
        };
        result.putArray("content").addObject().put("type", "text").put("text", text);
        return result;
    }
}
