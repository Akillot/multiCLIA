package core.external;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public final class McpConfig {

    public static final String FILE_NAME = "mcp.json";
    private static final String SERVERS = "mcpServers";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    public record Server(String id, List<String> command, Map<String, String> env) {

        public Server {
            command = List.copyOf(command);
            env = Map.copyOf(env);
            new AppManifest(id, id, "", "", command);
        }

        String fingerprint() {
            try {
                ObjectNode node = MAPPER.createObjectNode();
                node.set("command", MAPPER.valueToTree(command));
                node.set("env", MAPPER.valueToTree(new TreeMap<>(env)));
                byte[] hash = MessageDigest.getInstance("SHA-256")
                        .digest(MAPPER.writeValueAsBytes(node));
                return HexFormat.of().formatHex(hash);
            } catch (NoSuchAlgorithmException | JsonProcessingException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    public record Loaded(List<Server> servers, List<String> problems) {}

    private final Path file;

    public McpConfig(Path file) {
        this.file = file;
    }

    public Path file() {
        return file;
    }

    public synchronized Loaded read() throws IOException {
        List<Server> servers = new ArrayList<>();
        List<String> problems = new ArrayList<>();
        readServers().fields().forEachRemaining(entry -> {
            try {
                servers.add(parse(entry.getKey(), entry.getValue()));
            } catch (IllegalArgumentException e) {
                problems.add("MCP server '" + PlainText.singleLine(entry.getKey()) + "' in " + FILE_NAME
                        + " was not loaded: " + e.getMessage());
            }
        });
        return new Loaded(servers, problems);
    }

    public synchronized void add(Server server) throws IOException {
        ObjectNode root = readRoot();
        ObjectNode servers = root.withObject("/" + SERVERS);
        if (servers.has(server.id())) {
            throw new IllegalArgumentException("'" + server.id() + "' is already in " + file);
        }
        ObjectNode node = servers.putObject(server.id());
        node.put("command", server.command().get(0));
        ArrayNode args = node.putArray("args");
        server.command().subList(1, server.command().size()).forEach(args::add);
        if (!server.env().isEmpty()) node.set("env", MAPPER.valueToTree(server.env()));
        write(root);
    }

    public synchronized boolean remove(String id) throws IOException {
        ObjectNode root = readRoot();
        JsonNode servers = root.path(SERVERS);
        if (!servers.isObject() || !servers.has(id)) return false;
        ((ObjectNode) servers).remove(id);
        write(root);
        return true;
    }

    static Server parse(String id, JsonNode node) {
        if (!node.isObject()) throw new IllegalArgumentException("it must be an object");
        if (node.has("url")) {
            throw new IllegalArgumentException("remote servers (url) are not supported yet, only ones started by a command");
        }
        JsonNode program = node.get("command");
        if (program == null || !program.isTextual() || program.asText().isBlank()) {
            throw new IllegalArgumentException("'command' must be the program to run, e.g. \"npx\"");
        }

        List<String> command = new ArrayList<>();
        command.add(program.asText());
        JsonNode args = node.path("args");
        if (!args.isMissingNode() && !args.isNull()) {
            if (!args.isArray()) throw new IllegalArgumentException("'args' must be an array of strings");
            for (JsonNode arg : args) {
                if (!arg.isTextual()) throw new IllegalArgumentException("'args' must be an array of strings");
                command.add(arg.asText());
            }
        }

        Map<String, String> env = new LinkedHashMap<>();
        JsonNode envNode = node.path("env");
        if (!envNode.isMissingNode() && !envNode.isNull()) {
            if (!envNode.isObject()) throw new IllegalArgumentException("'env' must be an object of strings");
            envNode.fields().forEachRemaining(variable -> {
                if (!variable.getValue().isTextual()) {
                    throw new IllegalArgumentException("'env' must be an object of strings");
                }
                env.put(variable.getKey(), variable.getValue().asText());
            });
        }
        return new Server(id, command, env);
    }

    private JsonNode readServers() throws IOException {
        JsonNode servers = readRoot().path(SERVERS);
        if (servers.isMissingNode() || servers.isNull()) return MAPPER.createObjectNode();
        if (!servers.isObject()) throw new IOException("'" + SERVERS + "' in " + file + " must be an object");
        return servers;
    }

    private ObjectNode readRoot() throws IOException {
        if (!Files.exists(file)) return MAPPER.createObjectNode();
        JsonNode root;
        try {
            root = MAPPER.readTree(Files.readString(file, StandardCharsets.UTF_8));
        } catch (JsonProcessingException e) {
            throw new IOException(file + " is not valid JSON: " + e.getOriginalMessage(), e);
        }
        if (root == null || root.isMissingNode()) return MAPPER.createObjectNode();
        if (!root.isObject()) throw new IOException(file + " must be a JSON object");
        return (ObjectNode) root;
    }

    private void write(ObjectNode root) throws IOException {
        Files.createDirectories(file.getParent());
        Path temp = file.resolveSibling(FILE_NAME + ".tmp");
        Files.writeString(temp, MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(root) + "\n",
                StandardCharsets.UTF_8);
        Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }
}
