package core.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import core.commands.CommandHandler;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class McpServerTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private final McpServer server = new McpServer(CommandHandler.createRegistry());

    private JsonNode send(String json) throws Exception {
        return MAPPER.readTree(server.handleLine(json).orElseThrow());
    }

    private JsonNode call(String tool, String arguments) throws Exception {
        return send("{\"jsonrpc\":\"2.0\",\"id\":7,\"method\":\"tools/call\",\"params\":{\"name\":\"" + tool
                + "\",\"arguments\":" + arguments + "}}").path("result");
    }

    private List<String> toolNames() throws Exception {
        List<String> names = new ArrayList<>();
        send("{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\"}").path("result").path("tools")
                .forEach(tool -> names.add(tool.path("name").asText()));
        return names;
    }

    @Test
    void initializeAnswersWithToolsCapability() throws Exception {
        JsonNode answer = send("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"2025-06-18\"}}");

        assertEquals(1, answer.path("id").asInt());
        assertEquals("2025-06-18", answer.path("result").path("protocolVersion").asText());
        assertTrue(answer.path("result").path("capabilities").has("tools"));
        assertEquals("multiclia", answer.path("result").path("serverInfo").path("name").asText());
    }

    @Test
    void listsSafeBuiltInActionsOnly() throws Exception {
        List<String> names = toolNames();

        assertTrue(names.containsAll(List.of("time_now", "time_calendar", "network_ip", "network_ports", "network_ping", "network_http", "crypto_hash", "weather_city", "qr_make", "settings_cpu", "settings_memory", "settings_java")), names.toString());
        assertTrue(names.containsAll(List.of("notify_send", "web_read", "calc_eval", "calc_convert")), names.toString());
        assertTrue(names.stream().noneMatch(name -> name.matches("(ai|apps|files|clipboard|notes)_.*")), names.toString());
        assertTrue(names.stream().noneMatch(name -> name.equals("notify_remind")), names.toString());
        assertTrue(names.stream().allMatch(name -> name.matches("[A-Za-z0-9_-]{1,64}")), names.toString());
    }

    @Test
    void toolSchemaComesFromParams() throws Exception {
        JsonNode hash = null;
        for (JsonNode tool : send("{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\"}").path("result").path("tools")) {
            if (tool.path("name").asText().equals("crypto_hash")) hash = tool;
        }

        assertEquals("string", hash.path("inputSchema").path("properties").path("text").path("type").asText());
        assertEquals("text", hash.path("inputSchema").path("required").get(0).asText());
    }

    @Test
    void callRunsTheAction() throws Exception {
        JsonNode result = call("crypto_hash", "{\"text\":\"abc\"}");

        assertFalse(result.path("isError").asBoolean());
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                result.path("content").get(0).path("text").asText());
    }

    @Test
    void textWithSpacesAndQuotesStaysOneArgument() throws Exception {
        JsonNode viaTool = call("crypto_hash", "{\"text\":\"say \\\"hi\\\" & more\"}");
        String expected = new core.commands.ActionRunner(CommandHandler.createRegistry())
                .run(List.of("crypto.hash", "say \"hi\" & more"));

        assertEquals(expected, viaTool.path("content").get(0).path("text").asText());
    }

    @Test
    void mistakesComeBackAsToolErrors() throws Exception {
        assertTrue(call("crypto_hash", "{}").path("isError").asBoolean());
        assertTrue(call("crypto_hash", "{\"text\":\"a\",\"extra\":\"b\"}").path("isError").asBoolean());
        assertTrue(call("ai_ask", "{\"prompt\":\"hi\"}").path("isError").asBoolean());
        assertTrue(call("nope", "{}").path("isError").asBoolean());
    }

    @Test
    void optionalParamCanBeLeftOut() throws Exception {
        JsonNode result = call("time_now", "{}");

        assertFalse(result.path("isError").asBoolean(), result.toString());
    }

    @Test
    void notificationsGetNoAnswer() {
        assertTrue(server.handleLine("{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}").isEmpty());
    }

    @Test
    void brokenJsonAndUnknownMethodsAreJsonRpcErrors() throws Exception {
        assertEquals(-32700, send("{ nope").path("error").path("code").asInt());
        assertEquals(-32601, send("{\"jsonrpc\":\"2.0\",\"id\":3,\"method\":\"resources/list\"}").path("error").path("code").asInt());
    }

    @Test
    void serveAnswersLineByLine() throws Exception {
        String input = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"ping\"}\n"
                + "{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}\n\n"
                + "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/call\",\"params\":{\"name\":\"crypto_hash\",\"arguments\":{\"text\":\"abc\"}}}\n";
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        server.serve(new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)), out);

        String[] lines = out.toString(StandardCharsets.UTF_8).split("\n");
        assertEquals(2, lines.length);
        assertEquals(1, MAPPER.readTree(lines[0]).path("id").asInt());
        assertEquals(2, MAPPER.readTree(lines[1]).path("id").asInt());
    }

    @Test
    void clientConfigPointsAtThisJar() throws Exception {
        JsonNode config = MAPPER.readTree(McpServer.clientConfig("/usr/bin/java", "/opt/multiclia.jar"));
        JsonNode server = config.path("mcpServers").path("multiclia");

        assertEquals("/usr/bin/java", server.path("command").asText());
        assertEquals(List.of("-jar", "/opt/multiclia.jar", "--mcp"),
                MAPPER.convertValue(server.path("args"), List.class));
    }

    @Test
    void servedToolsAreMarkedReadOnly() throws Exception {
        for (JsonNode tool : send("{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\"}").path("result").path("tools")) {
            assertTrue(tool.path("annotations").path("readOnlyHint").asBoolean(), tool.toString());
        }
    }
}
