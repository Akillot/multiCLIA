package core.external;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import core.app.Action;
import core.app.App;
import core.app.Args;
import core.app.Param;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class ExternalApp implements App, AutoCloseable {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Duration TIMEOUT = Duration.ofSeconds(60);
    private static final Set<String> PASSED_ENVIRONMENT = Set.of(
            "PATH", "HOME", "USER", "LOGNAME", "SHELL", "TERM", "TMPDIR", "LANG", "LC_ALL", "LC_CTYPE",
            "USERPROFILE", "USERNAME", "APPDATA", "LOCALAPPDATA", "TEMP", "TMP", "PATHEXT", "SYSTEMROOT", "COMSPEC");

    public interface Fingerprint {
        String get() throws IOException;
    }

    public record Origin(String trustKey, String where, Path workDir, Map<String, String> env,
                         Fingerprint fingerprint, boolean fromConfig) {

        public Origin {
            env = Map.copyOf(env);
        }

        static Origin folder(String id, Path folder) {
            return new Origin(id, "folder " + folder, folder, Map.of(), () -> TrustStore.fingerprint(folder), false);
        }

        static Origin config(McpConfig.Server server, Path configFile, Path dataDir) {
            return new Origin("mcp:" + server.id(), configFile.toString(), dataDir, server.env(),
                    server::fingerprint, true);
        }
    }

    private final AppManifest manifest;
    private final Origin origin;
    private final Path dataDir;
    private final TrustStore trustStore;
    private final AppUi ui;

    private volatile McpClient client;
    private List<Action> actions = List.of();

    public ExternalApp(AppManifest manifest, Origin origin, Path dataDir, TrustStore trustStore, AppUi ui) {
        this.manifest = manifest;
        this.origin = origin;
        this.dataDir = dataDir;
        this.trustStore = trustStore;
        this.ui = ui;
    }

    @Override public String id() { return manifest.id(); }
    @Override public String name() { return manifest.name(); }
    @Override public String description() { return manifest.description(); }

    public String version() {
        return manifest.version();
    }

    public boolean isFromConfig() {
        return origin.fromConfig();
    }

    public synchronized boolean isRunning() {
        return client != null && client.isAlive();
    }

    @Override
    public synchronized List<Action> actions() {
        if (!isRunning()) start();
        return actions;
    }

    @Override
    public void run() {
        actions();
        ui.openPage(this, manifest);
    }

    @Override
    public synchronized void close() {
        if (client != null) client.close();
        client = null;
        actions = List.of();
    }

    void stopNow() {
        McpClient current = client;
        if (current != null) current.close();
    }

    private void start() {
        close();
        try {
            requireTrust();
            Files.createDirectories(dataDir);
            client = McpClient.start(processBuilder(), TIMEOUT);
            actions = toActions(client.listTools());
            ui.started(manifest);
        } catch (IOException e) {
            close();
            throw new IllegalStateException("App '" + id() + "' could not start: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            close();
            Thread.currentThread().interrupt();
            throw new IllegalStateException("App '" + id() + "' start was interrupted", e);
        }
    }

    private void requireTrust() throws IOException {
        String fingerprint = origin.fingerprint().get();
        TrustStore.Status status = trustStore.status(origin.trustKey(), fingerprint);
        if (status == TrustStore.Status.TRUSTED) return;

        if (!ui.allow(manifest, origin.where(), status == TrustStore.Status.CHANGED)) {
            throw new IllegalStateException("App '" + id() + "' was not started: you did not allow it");
        }
        trustStore.trust(origin.trustKey(), fingerprint);
    }

    static boolean isPassed(String variable) {
        return PASSED_ENVIRONMENT.contains(variable.toUpperCase(Locale.ROOT));
    }

    private ProcessBuilder processBuilder() {
        List<String> command = new ArrayList<>(manifest.command());
        if (command.get(0).startsWith("./")) {
            command.set(0, origin.workDir().resolve(command.get(0)).normalize().toString());
        }

        ProcessBuilder builder = new ProcessBuilder(command).directory(origin.workDir().toFile());
        Map<String, String> environment = builder.environment();
        environment.keySet().removeIf(name -> !isPassed(name));
        environment.putAll(origin.env());
        environment.put("MULTICLIA_DATA_DIR", dataDir.toString());
        environment.put("PYTHONDONTWRITEBYTECODE", "1");
        return builder;
    }

    private List<Action> toActions(List<McpClient.Tool> tools) {
        List<Action> result = new ArrayList<>();
        Set<String> names = new HashSet<>();
        for (McpClient.Tool tool : tools) {
            if (!tool.name().matches("[A-Za-z0-9_.-]+") || !names.add(tool.name().toLowerCase(Locale.ROOT))) continue;
            Action action = new Action(tool.name(), PlainText.singleLine(tool.description()),
                    toParams(tool.inputSchema()), args -> call(tool, args));
            result.add(tool.readOnly() ? action : action.changing());
        }
        return List.copyOf(result);
    }

    static List<Param> toParams(JsonNode schema) {
        Set<String> requiredNames = new HashSet<>();
        schema.path("required").forEach(name -> requiredNames.add(name.asText()));

        List<Param> required = new ArrayList<>();
        List<Param> optional = new ArrayList<>();
        schema.path("properties").fields().forEachRemaining(property -> {
            String name = property.getKey();
            String description = PlainText.singleLine(property.getValue().path("description").asText(""));
            if (requiredNames.contains(name)) {
                required.add(Param.required(name, description));
            } else {
                optional.add(Param.optional(name, description));
            }
        });
        required.addAll(optional);
        return List.copyOf(required);
    }

    private String call(McpClient.Tool tool, Args args) throws IOException, InterruptedException {
        McpClient current;
        synchronized (this) {
            if (!isRunning()) start();
            current = client;
        }
        JsonNode result = current.callTool(tool.name(), toArguments(tool.inputSchema(), args));
        String text = toText(result);
        if (result.path("isError").asBoolean(false)) {
            throw new IllegalStateException(text.isBlank() ? "App '" + id() + "' reported an error" : text);
        }
        return text;
    }

    static ObjectNode toArguments(JsonNode schema, Args args) {
        ObjectNode arguments = MAPPER.createObjectNode();
        schema.path("properties").fields().forEachRemaining(property -> {
            Optional<String> value = args.get(property.getKey());
            value.ifPresent(text -> arguments.set(property.getKey(),
                    toJson(property.getKey(), property.getValue().path("type").asText("string"), text)));
        });
        return arguments;
    }

    private static JsonNode toJson(String name, String type, String value) {
        if (type.equals("string")) return MAPPER.getNodeFactory().textNode(value);

        JsonNode parsed;
        try {
            parsed = MAPPER.readTree(value);
        } catch (JsonProcessingException e) {
            parsed = MAPPER.missingNode();
        }
        boolean matches = switch (type) {
            case "integer" -> parsed.isIntegralNumber();
            case "number" -> parsed.isNumber();
            case "boolean" -> parsed.isBoolean();
            case "array" -> parsed.isArray();
            case "object" -> parsed.isObject();
            default -> !parsed.isMissingNode();
        };
        if (!matches) {
            throw new IllegalArgumentException("Argument '" + name + "' must be " + type + ", got '" + value + "'");
        }
        return parsed;
    }

    static String toText(JsonNode result) {
        List<String> parts = new ArrayList<>();
        for (JsonNode item : result.path("content")) {
            String type = item.path("type").asText();
            parts.add(type.equals("text") ? item.path("text").asText() : "[" + type + "]");
        }
        if (parts.isEmpty() && result.hasNonNull("structuredContent")) {
            parts.add(result.get("structuredContent").toString());
        }
        return PlainText.clean(String.join("\n", parts)).stripTrailing();
    }
}
