package tools.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChatEndpointTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private final AtomicReference<String> lastPath = new AtomicReference<>();
    private final AtomicReference<JsonNode> lastBody = new AtomicReference<>();
    private HttpServer server;

    private URI serve(int status, String answer) throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            lastPath.set(exchange.getRequestURI().getPath());
            lastBody.set(MAPPER.readTree(exchange.getRequestBody().readAllBytes()));
            byte[] bytes = answer.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        return URI.create("http://127.0.0.1:" + server.getAddress().getPort());
    }

    @AfterEach
    void stop() {
        if (server != null) server.stop(0);
    }

    @Test
    void talksToOllamaChat() throws Exception {
        URI base = serve(200, "{\"message\":{\"role\":\"assistant\",\"content\":\"  привет  \"}}");

        String answer = new ChatEndpoint("local", base, "qwen3:8b", Duration.ofSeconds(10)).reply("hi");

        assertEquals("привет", answer);
        assertEquals("/api/chat", lastPath.get());
        assertEquals("qwen3:8b", lastBody.get().path("model").asText());
        assertFalse(lastBody.get().path("stream").asBoolean(true));
        assertEquals("hi", lastBody.get().path("messages").get(0).path("content").asText());
        assertFalse(lastBody.get().has("format"));
        assertEquals(ChatEndpoint.CONTEXT_TOKENS, lastBody.get().path("options").path("num_ctx").asInt());
        assertFalse(lastBody.get().path("options").has("num_predict"));
        assertEquals(ChatEndpoint.KEEP_ALIVE, lastBody.get().path("keep_alive").asText());
    }

    @Test
    void warmUpReadsThePromptAndAsksForOneToken() throws Exception {
        URI base = serve(200, "{\"message\":{\"content\":\"o\"}}");

        new ChatEndpoint("local", base, "qwen3:8b", Duration.ofSeconds(10))
                .warmUp(List.of(ChatEndpoint.Message.system("rules"), ChatEndpoint.Message.user("hi")));

        assertEquals("/api/chat", lastPath.get());
        assertEquals(1, lastBody.get().path("options").path("num_predict").asInt());
        assertEquals(ChatEndpoint.CONTEXT_TOKENS, lastBody.get().path("options").path("num_ctx").asInt());
        assertFalse(lastBody.get().path("think").asBoolean(true));
        assertEquals("rules", lastBody.get().path("messages").get(0).path("content").asText());
    }

    @Test
    void warmUpSkipsV1Servers() throws Exception {
        URI base = serve(200, "{}");

        new ChatEndpoint("lm", URI.create(base + "/v1"), "m", Duration.ofSeconds(10)).warmUp(List.of(ChatEndpoint.Message.user("hi")));

        assertEquals(null, lastPath.get());
    }

    @Test
    void schemaAndThinkingGoToOllamaFields() throws Exception {
        URI base = serve(200, "{\"message\":{\"content\":\"{\\\"steps\\\":[]}\"}}");
        JsonNode schema = MAPPER.readTree("{\"type\":\"object\"}");

        String answer = new ChatEndpoint("local", base, "qwen3:8b", Duration.ofSeconds(10))
                .reply(List.of(ChatEndpoint.Message.system("plan"), ChatEndpoint.Message.user("do x")), schema, false, Duration.ofSeconds(10));

        assertEquals("{\"steps\":[]}", answer);
        assertEquals(schema, lastBody.get().path("format"));
        assertFalse(lastBody.get().path("think").asBoolean(true));
        assertEquals(ChatEndpoint.CONTEXT_TOKENS, lastBody.get().path("options").path("num_ctx").asInt());
        assertEquals(ChatEndpoint.MAX_JSON_TOKENS, lastBody.get().path("options").path("num_predict").asInt());
        assertEquals("system", lastBody.get().path("messages").get(0).path("role").asText());
    }

    @Test
    void v1EndpointUsesChatCompletions() throws Exception {
        URI base = serve(200, "{\"choices\":[{\"message\":{\"content\":\"ok\"}}]}");
        JsonNode schema = MAPPER.readTree("{\"type\":\"object\"}");

        String answer = new ChatEndpoint("lm", URI.create(base + "/v1/"), "some-model", Duration.ofSeconds(10))
                .reply(List.of(ChatEndpoint.Message.user("x")), schema, null, Duration.ofSeconds(10));

        assertEquals("ok", answer);
        assertEquals("/v1/chat/completions", lastPath.get());
        assertEquals("json_schema", lastBody.get().path("response_format").path("type").asText());
        assertEquals(schema, lastBody.get().path("response_format").path("json_schema").path("schema"));
        assertFalse(lastBody.get().has("think"));
        assertFalse(lastBody.get().has("keep_alive"));
    }

    @Test
    void missingOllamaModelSaysHowToGetIt() throws Exception {
        URI base = serve(404, "{\"error\":\"model 'qwen9' not found\"}");

        IOException error = assertThrows(IOException.class,
                () -> new ChatEndpoint("local", base, "qwen9", Duration.ofSeconds(10)).reply("hi"));

        assertEquals("Model 'qwen9' is not downloaded. Run: ollama pull qwen9", error.getMessage());
    }

    @Test
    void serverErrorsAreReported() throws Exception {
        URI base = serve(500, "{\"error\":\"out of memory\"}");

        IOException error = assertThrows(IOException.class,
                () -> new ChatEndpoint("local", base, "m", Duration.ofSeconds(10)).reply("hi"));

        assertTrue(error.getMessage().contains("HTTP 500: out of memory"), error.getMessage());
    }

    @Test
    void stoppedServerSaysHowToStartIt() throws Exception {
        int port;
        try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            port = socket.getLocalPort();
        }
        URI base = URI.create("http://127.0.0.1:" + port);

        IOException error = assertThrows(IOException.class,
                () -> new ChatEndpoint("local", base, "m", Duration.ofSeconds(10)).reply("hi"));

        assertEquals("Cannot reach the model at " + base + ". Start it with: ollama serve", error.getMessage());
    }

    @Test
    void slowServerTimesOut() throws Exception {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            try {
                Thread.sleep(5_000);
            } catch (InterruptedException ignored) {
            }
            exchange.close();
        });
        server.start();
        URI base = URI.create("http://127.0.0.1:" + server.getAddress().getPort());

        IOException error = assertThrows(IOException.class,
                () -> new ChatEndpoint("local", base, "m", Duration.ofSeconds(1)).reply("hi"));

        assertEquals("Model 'local' gave no answer in 1 s", error.getMessage());
    }

    @Test
    void protocolFollowsThePath() {
        assertEquals(ChatEndpoint.Protocol.OLLAMA, ChatEndpoint.protocolOf(URI.create("http://localhost:11434")));
        assertEquals(ChatEndpoint.Protocol.CHAT_COMPLETIONS, ChatEndpoint.protocolOf(URI.create("http://localhost:1234/v1")));
    }
}
