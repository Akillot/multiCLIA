package tools.translate;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import tools.ai.AiConfig;
import tools.ai.ChatEndpoint;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LocalTranslatorTest {

    @Test
    void languageCodesBecomeNames() {
        assertEquals("German", LocalTranslator.languageName("de"));
        assertEquals("American English", LocalTranslator.languageName("EN-US"));
        assertEquals("Russian", LocalTranslator.languageName("ru-RU"));
        assertEquals("Esperanto", LocalTranslator.languageName("Esperanto"));
        assertThrows(IllegalArgumentException.class, () -> LocalTranslator.languageName("XX"));
    }

    @Test
    void prefersTheDefaultModelWhenItIsLocal() {
        AiConfig.Model claude = new AiConfig.Model("claude", List.of("claude", "-p"), Duration.ofMinutes(5));
        AiConfig.Model local = AiConfig.Model.atEndpoint("local", URI.create("http://localhost:11434"), "qwen3:8b", Duration.ofMinutes(5));

        assertEquals("local", LocalTranslator.localModel(new AiConfig.Loaded(Optional.of("claude"), List.of(claude, local), List.of()))
                .orElseThrow().name());
        assertTrue(LocalTranslator.localModel(new AiConfig.Loaded(Optional.of("claude"), List.of(claude), List.of())).isEmpty());
    }

    @Test
    void sendsTheTextAsDataAndReadsTheTranslation() throws Exception {
        AtomicReference<JsonNode> body = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            body.set(new ObjectMapper().readTree(exchange.getRequestBody().readAllBytes()));
            byte[] answer = "{\"message\":{\"content\":\"{\\\"translation\\\":\\\"Доброе утро /no_think\\\"}\"}}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, answer.length);
            exchange.getResponseBody().write(answer);
            exchange.close();
        });
        server.start();
        try {
            ChatEndpoint endpoint = new ChatEndpoint("local", URI.create("http://127.0.0.1:" + server.getAddress().getPort()),
                    "qwen3:8b", Duration.ofSeconds(10));

            String translation = LocalTranslator.translate(endpoint, "Guten Morgen", "RU");

            assertEquals("Доброе утро", translation);
            JsonNode user = new ObjectMapper().readTree(body.get().path("messages").get(1).path("content").asText());
            assertEquals("Russian", user.path("target").asText());
            assertEquals("Guten Morgen", user.path("text").asText());
            assertEquals(false, body.get().path("think").asBoolean(true));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void emptyOrBrokenAnswersAreErrors() {
        assertThrows(IOException.class, () -> LocalTranslator.answer("{\"translation\":\"  \"}"));
        assertThrows(IOException.class, () -> LocalTranslator.answer("Sure! Here is"));
    }
}
