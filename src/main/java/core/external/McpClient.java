package core.external;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import core.AppVersion;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

public final class McpClient implements AutoCloseable {

    public record Tool(String name, String description, JsonNode inputSchema, boolean readOnly) {
        public Tool(String name, String description, JsonNode inputSchema) {
            this(name, description, inputSchema, false);
        }
    }

    private static final String PROTOCOL_VERSION = "2025-06-18";
    private static final int METHOD_NOT_FOUND = -32601;
    private static final int STDERR_LINES = 5;
    private static final int MAX_TOOL_PAGES = 100;
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final Process process;
    private final OutputStream stdin;
    private final Duration timeout;
    private final AtomicLong nextId = new AtomicLong(1);
    private final Map<Long, CompletableFuture<JsonNode>> pending = new ConcurrentHashMap<>();
    private final Deque<String> stderrTail = new ArrayDeque<>();
    private final Thread stderrReader;
    private volatile boolean outputClosed;

    private McpClient(Process process, Duration timeout) {
        this.process = process;
        this.stdin = process.getOutputStream();
        this.timeout = timeout;
        this.stderrReader = startReader("mcp-stderr", process.getErrorStream(), this::rememberStderr, () -> {});
        startReader("mcp-stdout", process.getInputStream(), this::handleLine, this::failPending);
    }

    public static McpClient start(ProcessBuilder builder, Duration timeout) throws IOException, InterruptedException {
        McpClient client = new McpClient(builder.start(), timeout);
        try {
            client.initialize();
            return client;
        } catch (IOException | InterruptedException | RuntimeException e) {
            client.close();
            throw e;
        }
    }

    public List<Tool> listTools() throws IOException, InterruptedException {
        List<Tool> tools = new ArrayList<>();
        String cursor = null;
        for (int page = 0; page < MAX_TOOL_PAGES; page++) {
            ObjectNode params = MAPPER.createObjectNode();
            if (cursor != null) params.put("cursor", cursor);

            JsonNode result = request("tools/list", params);
            for (JsonNode tool : result.path("tools")) {
                tools.add(new Tool(tool.path("name").asText(), tool.path("description").asText(""),
                        tool.path("inputSchema"), tool.path("annotations").path("readOnlyHint").asBoolean(false)));
            }

            cursor = result.path("nextCursor").asText("");
            if (cursor.isEmpty()) return tools;
        }
        throw new IOException("the app returned too many pages of tools");
    }

    public JsonNode callTool(String name, ObjectNode arguments) throws IOException, InterruptedException {
        ObjectNode params = MAPPER.createObjectNode();
        params.put("name", name);
        params.set("arguments", arguments);
        return request("tools/call", params);
    }

    public boolean isAlive() {
        return process.isAlive() && !outputClosed;
    }

    @Override
    public void close() {
        List<ProcessHandle> children = process.descendants().toList();
        try {
            stdin.close();
        } catch (IOException ignored) {
            process.destroy();
        }

        boolean interrupted = false;
        try {
            if (!process.waitFor(1, TimeUnit.SECONDS)) {
                process.destroy();
                if (!process.waitFor(1, TimeUnit.SECONDS)) process.destroyForcibly();
            }
        } catch (InterruptedException e) {
            interrupted = true;
            process.destroyForcibly();
        }
        children.forEach(ProcessHandle::destroy);
        if (interrupted) Thread.currentThread().interrupt();
    }

    private void initialize() throws IOException, InterruptedException {
        ObjectNode params = MAPPER.createObjectNode();
        params.put("protocolVersion", PROTOCOL_VERSION);
        params.putObject("capabilities");
        params.putObject("clientInfo").put("name", "MultiCLIA").put("version", AppVersion.number());
        request("initialize", params);

        ObjectNode initialized = MAPPER.createObjectNode();
        initialized.put("jsonrpc", "2.0");
        initialized.put("method", "notifications/initialized");
        send(initialized);
    }

    private JsonNode request(String method, ObjectNode params) throws IOException, InterruptedException {
        long id = nextId.getAndIncrement();
        CompletableFuture<JsonNode> response = new CompletableFuture<>();
        pending.put(id, response);
        try {
            if (outputClosed) throw stopped();

            ObjectNode message = MAPPER.createObjectNode();
            message.put("jsonrpc", "2.0");
            message.put("id", id);
            message.put("method", method);
            message.set("params", params);
            try {
                send(message);
            } catch (IOException e) {
                throw stopped();
            }

            JsonNode answer = response.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
            if (answer.hasNonNull("error")) {
                throw new IOException(PlainText.clean(answer.path("error").path("message").asText("unknown error")));
            }
            return answer.path("result");
        } catch (TimeoutException e) {
            throw new IOException("the app did not answer '" + method + "' in " + timeout.toSeconds() + " s" + stderr());
        } catch (ExecutionException e) {
            throw stopped();
        } finally {
            pending.remove(id);
        }
    }

    private void send(ObjectNode message) throws IOException {
        byte[] line = (MAPPER.writeValueAsString(message) + "\n").getBytes(StandardCharsets.UTF_8);
        synchronized (stdin) {
            stdin.write(line);
            stdin.flush();
        }
    }

    private void handleLine(String line) {
        JsonNode message;
        try {
            message = MAPPER.readTree(line);
        } catch (JsonProcessingException e) {
            return;
        }

        if (message.has("method")) {
            if (message.has("id")) answerServerRequest(message);
            return;
        }

        CompletableFuture<JsonNode> response = pending.get(message.path("id").asLong(-1));
        if (response != null) response.complete(message);
    }

    private void answerServerRequest(JsonNode request) {
        ObjectNode answer = MAPPER.createObjectNode();
        answer.put("jsonrpc", "2.0");
        answer.set("id", request.get("id"));
        if (request.path("method").asText().equals("ping")) {
            answer.putObject("result");
        } else {
            answer.putObject("error").put("code", METHOD_NOT_FOUND).put("message", "Method not supported");
        }
        try {
            send(answer);
        } catch (IOException e) {
            failPending();
        }
    }

    private void failPending() {
        outputClosed = true;
        pending.values().forEach(response -> response.completeExceptionally(new IOException("output closed")));
    }

    private IOException stopped() throws InterruptedException {
        stderrReader.join(500);
        return new IOException("the app stopped unexpectedly" + stderr());
    }

    private void rememberStderr(String line) {
        synchronized (stderrTail) {
            stderrTail.addLast(PlainText.singleLine(line));
            if (stderrTail.size() > STDERR_LINES) stderrTail.removeFirst();
        }
    }

    private String stderr() {
        synchronized (stderrTail) {
            return stderrTail.isEmpty() ? "" : ". Last output: " + String.join(" | ", stderrTail);
        }
    }

    private static Thread startReader(String name, InputStream stream, Consumer<String> onLine,
                                      Runnable onEnd) {
        Thread thread = new Thread(() -> {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                    onLine.accept(line);
                }
            } catch (IOException ignored) {
            } finally {
                onEnd.run();
            }
        }, name);
        thread.setDaemon(true);
        thread.start();
        return thread;
    }
}
