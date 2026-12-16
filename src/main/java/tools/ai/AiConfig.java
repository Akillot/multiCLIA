package tools.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;

public final class AiConfig {

    public static final String FILE_NAME = "ai.json";
    static final Duration DEFAULT_TIMEOUT = Duration.ofMinutes(5);
    private static final String DEFAULT = "default";
    private static final String MODELS = "models";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    public record Model(String name, List<String> command, Duration timeout, CommandModel.PromptInput input,
                        Path directory, URI endpoint, String remoteModel) {

        public Model(String name, List<String> command, Duration timeout) {
            this(name, command, timeout, CommandModel.PromptInput.STDIN, null);
        }

        public Model(String name, List<String> command, Duration timeout, CommandModel.PromptInput input) {
            this(name, command, timeout, input, null);
        }

        public Model(String name, List<String> command, Duration timeout, CommandModel.PromptInput input, Path directory) {
            this(name, command, timeout, input, directory, null, null);
        }

        public static Model atEndpoint(String name, URI endpoint, String remoteModel, Duration timeout) {
            return new Model(name, List.of(), timeout, CommandModel.PromptInput.STDIN, null, endpoint, remoteModel);
        }

        public Model {
            if (name == null || !name.matches("[a-z0-9][a-z0-9_-]*")) {
                throw new IllegalArgumentException("Model name '" + name
                        + "' must be lowercase letters, digits, '-' or '_', e.g. claude or local");
            }
            if (command == null) command = List.of();
            boolean byCommand = !command.isEmpty();
            if (byCommand && endpoint != null) {
                throw new IllegalArgumentException("Model '" + name + "' has both a command and an endpoint, keep one");
            }
            if (byCommand && command.get(0).isBlank() || !byCommand && endpoint == null) {
                throw new IllegalArgumentException("Model '" + name + "' needs a command, e.g. claude -p, or an endpoint and a model");
            }
            if (endpoint != null) {
                String scheme = endpoint.getScheme() == null ? "" : endpoint.getScheme();
                if (!scheme.equals("http") && !scheme.equals("https") || endpoint.getHost() == null) {
                    throw new IllegalArgumentException("Endpoint of '" + name + "' must look like http://localhost:11434, got '" + endpoint + "'");
                }
                if (remoteModel == null || remoteModel.isBlank()) {
                    throw new IllegalArgumentException("Model '" + name + "' at " + endpoint + " needs a model name, e.g. qwen3:8b");
                }
            }
            command = List.copyOf(command);
            if (input == null) input = CommandModel.PromptInput.STDIN;
        }

        public boolean atEndpoint() {
            return endpoint != null;
        }

        public String describe() {
            return atEndpoint() ? remoteModel + " at " + endpoint : String.join(" ", command);
        }

        public ChatModel toChatModel() {
            if (atEndpoint()) return new ChatEndpoint(name, endpoint, remoteModel, timeout);
            List<String> expanded = command.stream().map(word -> word.startsWith("~") ? expandHome(word).toString() : word).toList();
            return new CommandModel(name, expanded, timeout, input, directory);
        }
    }

    public record Loaded(Optional<String> defaultName, List<Model> models, List<String> problems) {

        public Optional<Model> find(String name) {
            return models.stream().filter(model -> model.name().equals(name)).findFirst();
        }

        public Optional<Model> defaultModel() {
            return defaultName.flatMap(this::find).or(() -> models.stream().findFirst());
        }
    }

    private final Path file;

    public AiConfig(Path file) {
        this.file = file;
    }

    public Path file() {
        return file;
    }

    public synchronized Loaded read() throws IOException {
        ObjectNode root = readRoot();
        List<Model> models = new ArrayList<>();
        List<String> problems = new ArrayList<>();

        JsonNode modelsNode = root.path(MODELS);
        if (!modelsNode.isMissingNode() && !modelsNode.isObject()) {
            throw new IOException("'" + MODELS + "' in " + file + " must be an object");
        }
        modelsNode.fields().forEachRemaining(entry -> {
            try {
                models.add(parse(entry.getKey(), entry.getValue()));
            } catch (IllegalArgumentException e) {
                problems.add("AI model '" + entry.getKey() + "' in " + FILE_NAME + " was not loaded: " + e.getMessage());
            }
        });

        JsonNode defaultNode = root.path(DEFAULT);
        Optional<String> defaultName = defaultNode.isTextual() ? Optional.of(defaultNode.asText()) : Optional.empty();
        return new Loaded(defaultName, models, problems);
    }

    public synchronized boolean add(Model model) throws IOException {
        ObjectNode root = readRoot();
        ObjectNode models = root.withObject("/" + MODELS);
        if (models.has(model.name())) {
            throw new IllegalArgumentException("'" + model.name() + "' is already in " + file
                    + ". Remove it first with ai.remove " + model.name());
        }
        ObjectNode node = models.putObject(model.name());
        if (model.atEndpoint()) {
            node.put("endpoint", model.endpoint().toString());
            node.put("model", model.remoteModel());
        } else {
            ArrayNode command = node.putArray("command");
            model.command().forEach(command::add);
        }
        if (!model.timeout().equals(DEFAULT_TIMEOUT)) node.put("timeoutSeconds", model.timeout().toSeconds());
        if (model.input() == CommandModel.PromptInput.ARGUMENT) node.put("prompt", "argument");
        if (model.directory() != null) node.put("directory", model.directory().toString());

        boolean becameDefault = !root.path(DEFAULT).isTextual() || !models.has(root.path(DEFAULT).asText());
        if (becameDefault) root.put(DEFAULT, model.name());
        write(root);
        return becameDefault;
    }

    public synchronized void use(String name) throws IOException {
        ObjectNode root = readRoot();
        if (!root.path(MODELS).has(name)) throw unknown(name);
        root.put(DEFAULT, name);
        write(root);
    }

    public synchronized void remove(String name) throws IOException {
        ObjectNode root = readRoot();
        JsonNode models = root.path(MODELS);
        if (!models.isObject() || !models.has(name)) throw unknown(name);
        ((ObjectNode) models).remove(name);

        if (root.path(DEFAULT).asText().equals(name)) {
            Iterator<String> left = models.fieldNames();
            if (left.hasNext()) root.put(DEFAULT, left.next());
            else root.remove(DEFAULT);
        }
        write(root);
    }

    static Model parse(String name, JsonNode node) {
        if (!node.isObject()) throw new IllegalArgumentException("it must be an object");
        if (node.has("url") || node.has("apiKey")) {
            throw new IllegalArgumentException("models reached by an API key are not supported yet, use a command or a local endpoint");
        }
        URI endpoint = null;
        String remoteModel = null;
        List<String> command = new ArrayList<>();
        if (node.has("endpoint")) {
            if (node.has("command")) throw new IllegalArgumentException("use either 'command' or 'endpoint', not both");
            if (!node.path("endpoint").isTextual()) throw new IllegalArgumentException("'endpoint' must be a URL, e.g. \"http://localhost:11434\"");
            try {
                endpoint = URI.create(node.path("endpoint").asText().strip());
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("'endpoint' must be a URL, e.g. \"http://localhost:11434\"");
            }
            remoteModel = node.path("model").asText("").strip();
        } else {
            JsonNode commandNode = node.path("command");
            if (!commandNode.isArray()) {
                throw new IllegalArgumentException("'command' must be an array of strings, e.g. [\"claude\", \"-p\"], or give an 'endpoint'");
            }
            for (JsonNode word : commandNode) {
                if (!word.isTextual()) throw new IllegalArgumentException("'command' must be an array of strings");
                command.add(word.asText());
            }
        }

        Duration timeout = DEFAULT_TIMEOUT;
        JsonNode seconds = node.path("timeoutSeconds");
        if (!seconds.isMissingNode()) {
            if (!seconds.canConvertToLong() || seconds.asLong() < 1) {
                throw new IllegalArgumentException("'timeoutSeconds' must be a whole number above 0");
            }
            timeout = Duration.ofSeconds(seconds.asLong());
        }
        CommandModel.PromptInput input = switch (node.path("prompt").asText("stdin")) {
            case "stdin" -> CommandModel.PromptInput.STDIN;
            case "argument" -> CommandModel.PromptInput.ARGUMENT;
            default -> throw new IllegalArgumentException("'prompt' must be \"stdin\" or \"argument\"");
        };
        Path directory = null;
        JsonNode folder = node.path("directory");
        if (!folder.isMissingNode()) {
            if (!folder.isTextual() || folder.asText().isBlank()) {
                throw new IllegalArgumentException("'directory' must be a folder path, e.g. \"~/notes\"");
            }
            directory = expandHome(folder.asText());
        }
        return new Model(name, command, timeout, input, directory, endpoint, remoteModel);
    }

    static Path expandHome(String path) {
        boolean fromHome = path.equals("~") || path.startsWith("~/") || path.startsWith("~\\");
        return fromHome ? Path.of(System.getProperty("user.home") + path.substring(1)) : Path.of(path);
    }

    private IllegalArgumentException unknown(String name) {
        return new IllegalArgumentException("No AI model '" + name + "'. Type ai.list to see them");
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
