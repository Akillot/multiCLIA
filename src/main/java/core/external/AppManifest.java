package core.external;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public record AppManifest(String id,
                          String name,
                          String version,
                          String description,
                          List<String> aliases,
                          List<String> command) {

    public static final String FILE_NAME = "manifest.json";

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Pattern COMMAND_NAME = Pattern.compile("[a-z0-9][a-z0-9_-]{0,31}");

    public AppManifest {
        requireCommandName("id", id);
        aliases = List.copyOf(aliases);
        aliases.forEach(alias -> requireCommandName("alias", alias));
        command = List.copyOf(command);
        if (command.isEmpty() || command.get(0).isBlank()) {
            throw new IllegalArgumentException("'command' must contain the program to run, e.g. [\"python3\", \"server.py\"]");
        }
        for (String part : command) {
            if (part.contains("\n") || !PlainText.clean(part).equals(part)) {
                throw new IllegalArgumentException("'command' must not contain control characters");
            }
        }
    }

    public static AppManifest load(Path appDir) throws IOException {
        Path file = appDir.resolve(FILE_NAME);
        if (!Files.isRegularFile(file)) {
            throw new IOException(FILE_NAME + " is missing");
        }

        AppManifest manifest = parse(Files.readString(file));
        String folder = appDir.getFileName().toString();
        if (!manifest.id().equals(folder)) {
            throw new IOException("id '" + manifest.id() + "' must match the folder name '" + folder + "'");
        }
        return manifest;
    }

    static AppManifest parse(String json) throws IOException {
        JsonNode root;
        try {
            root = MAPPER.readTree(json);
        } catch (JsonProcessingException e) {
            throw new IOException(FILE_NAME + " is not valid JSON: " + e.getOriginalMessage(), e);
        }
        if (!root.isObject()) {
            throw new IOException(FILE_NAME + " must be a JSON object");
        }

        try {
            String id = text(root, "id", null);
            return new AppManifest(id,
                    text(root, "name", id),
                    text(root, "version", "0.0.0"),
                    text(root, "description", ""),
                    textList(root, "aliases"),
                    textList(root, "command"));
        } catch (IllegalArgumentException e) {
            throw new IOException(FILE_NAME + ": " + e.getMessage(), e);
        }
    }

    private static String text(JsonNode root, String field, String fallback) {
        JsonNode node = root.get(field);
        if (node == null || node.isNull()) {
            if (fallback == null) throw new IllegalArgumentException("'" + field + "' is missing");
            return fallback;
        }
        if (!node.isTextual()) {
            throw new IllegalArgumentException("'" + field + "' must be a string");
        }
        return PlainText.singleLine(node.asText());
    }

    private static List<String> textList(JsonNode root, String field) {
        JsonNode node = root.get(field);
        if (node == null || node.isNull()) return List.of();
        if (!node.isArray()) {
            throw new IllegalArgumentException("'" + field + "' must be an array of strings");
        }

        List<String> values = new ArrayList<>();
        for (JsonNode item : node) {
            if (!item.isTextual()) {
                throw new IllegalArgumentException("'" + field + "' must be an array of strings");
            }
            values.add(item.asText());
        }
        return values;
    }

    private static void requireCommandName(String field, String value) {
        if (value == null || !COMMAND_NAME.matcher(value).matches()) {
            throw new IllegalArgumentException(field + " '" + value
                    + "' must be 1-32 characters: lowercase latin letters, digits, '-' or '_'");
        }
    }
}
