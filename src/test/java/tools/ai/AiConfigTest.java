package tools.ai;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiConfigTest {

    @TempDir
    Path home;

    private AiConfig config() {
        return new AiConfig(home.resolve(AiConfig.FILE_NAME));
    }

    private static AiConfig.Model model(String name, String... command) {
        return new AiConfig.Model(name, List.of(command), AiConfig.DEFAULT_TIMEOUT);
    }

    @Test
    void noFileMeansNoModels() throws IOException {
        AiConfig.Loaded loaded = config().read();

        assertEquals(List.of(), loaded.models());
        assertEquals(Optional.empty(), loaded.defaultModel());
    }

    @Test
    void firstAddedModelBecomesDefault() throws IOException {
        AiConfig config = config();

        assertTrue(config.add(model("claude", "claude", "-p")));
        assertFalse(config.add(model("local", "ollama", "run", "qwen3")));

        AiConfig.Loaded loaded = config.read();
        assertEquals("claude", loaded.defaultModel().orElseThrow().name());
        assertEquals(List.of("ollama", "run", "qwen3"), loaded.find("local").orElseThrow().command());
    }

    @Test
    void useSwitchesTheDefault() throws IOException {
        AiConfig config = config();
        config.add(model("claude", "claude", "-p"));
        config.add(model("local", "ollama", "run", "qwen3"));

        config.use("local");

        assertEquals("local", config.read().defaultModel().orElseThrow().name());
    }

    @Test
    void useOrRemoveOfUnknownModelFails() {
        assertThrows(IllegalArgumentException.class, () -> config().use("ghost"));
        assertThrows(IllegalArgumentException.class, () -> config().remove("ghost"));
    }

    @Test
    void removingTheDefaultPicksAnotherOne() throws IOException {
        AiConfig config = config();
        config.add(model("claude", "claude", "-p"));
        config.add(model("local", "ollama", "run", "qwen3"));

        config.remove("claude");

        assertEquals("local", config.read().defaultModel().orElseThrow().name());
        config.remove("local");
        assertEquals(Optional.empty(), config.read().defaultModel());
    }

    @Test
    void sameNameTwiceIsRefused() throws IOException {
        AiConfig config = config();
        config.add(model("claude", "claude", "-p"));

        assertThrows(IllegalArgumentException.class, () -> config.add(model("claude", "other")));
    }

    @Test
    void badNamesAndEmptyCommandsAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> model("Claude", "claude"));
        assertThrows(IllegalArgumentException.class, () -> model("a.b", "claude"));
        assertThrows(IllegalArgumentException.class, () -> model("ok"));
    }

    @Test
    void handWrittenFileIsReadWithTimeoutAndProblems() throws IOException {
        Files.writeString(home.resolve(AiConfig.FILE_NAME), """
                {"default": "local",
                 "models": {
                   "local": {"command": ["ollama", "run", "qwen3"], "timeoutSeconds": 30},
                   "cloud": {"url": "https://example.com", "apiKey": "X"},
                   "broken": {"command": "claude -p"}
                 }}""");

        AiConfig.Loaded loaded = config().read();

        assertEquals(List.of("local"), loaded.models().stream().map(AiConfig.Model::name).toList());
        assertEquals(Duration.ofSeconds(30), loaded.find("local").orElseThrow().timeout());
        assertEquals(2, loaded.problems().size(), loaded.problems().toString());
        assertTrue(loaded.problems().get(0).contains("API key"), loaded.problems().get(0));
    }

    @Test
    void defaultPointingNowhereFallsBackToFirstModel() throws IOException {
        Files.writeString(home.resolve(AiConfig.FILE_NAME),
                "{\"default\": \"gone\", \"models\": {\"local\": {\"command\": [\"ollama\"]}}}");

        assertEquals("local", config().read().defaultModel().orElseThrow().name());
    }

    @Test
    void invalidJsonIsAnIOException() throws IOException {
        Files.writeString(home.resolve(AiConfig.FILE_NAME), "{ nope");

        IOException error = assertThrows(IOException.class, () -> config().read());
        assertTrue(error.getMessage().contains("not valid JSON"), error.getMessage());
    }

    @Test
    void promptInputIsStdinUnlessSaidOtherwise() throws IOException {
        Files.writeString(home.resolve(AiConfig.FILE_NAME), """
                {"models": {
                   "piped": {"command": ["a"]},
                   "arg": {"command": ["b"], "prompt": "argument"},
                   "bad": {"command": ["c"], "prompt": "carrier pigeon"}
                 }}""");

        AiConfig.Loaded loaded = config().read();

        assertEquals(CommandModel.PromptInput.STDIN, loaded.find("piped").orElseThrow().input());
        assertEquals(CommandModel.PromptInput.ARGUMENT, loaded.find("arg").orElseThrow().input());
        assertEquals(1, loaded.problems().size(), loaded.problems().toString());
        assertTrue(loaded.problems().get(0).contains("'prompt'"), loaded.problems().get(0));
    }

    @Test
    void argumentModeIsSavedAndReadBack() throws IOException {
        AiConfig config = config();
        config.add(new AiConfig.Model("arg", List.of("b"), AiConfig.DEFAULT_TIMEOUT, CommandModel.PromptInput.ARGUMENT));
        config.add(model("piped", "a"));

        assertEquals(CommandModel.PromptInput.ARGUMENT, config.read().find("arg").orElseThrow().input());
        assertFalse(Files.readString(config.file()).contains("stdin"));
    }

    @Test
    void directoryIsReadWithHomeExpanded() throws IOException {
        Files.writeString(home.resolve(AiConfig.FILE_NAME), """
                {"models": {
                   "notes": {"command": ["a"], "directory": "~/notes"},
                   "here": {"command": ["b"]},
                   "bad": {"command": ["c"], "directory": 5}
                 }}""");

        AiConfig.Loaded loaded = config().read();

        assertEquals(Path.of(System.getProperty("user.home"), "notes"), loaded.find("notes").orElseThrow().directory());
        assertEquals(null, loaded.find("here").orElseThrow().directory());
        assertTrue(loaded.problems().get(0).contains("'directory'"), loaded.problems().toString());
    }

    @Test
    void endpointModelsAreReadAndWritten() throws Exception {
        AiConfig config = new AiConfig(home.resolve("ai.json"));
        config.add(AiConfig.Model.atEndpoint("local", java.net.URI.create("http://localhost:11434"), "qwen3:8b", AiConfig.DEFAULT_TIMEOUT));

        String json = java.nio.file.Files.readString(home.resolve("ai.json"));
        AiConfig.Model model = config.read().find("local").orElseThrow();

        assertTrue(json.contains("\"endpoint\" : \"http://localhost:11434\""), json);
        assertTrue(json.contains("\"model\" : \"qwen3:8b\""), json);
        assertFalse(json.contains("command"), json);
        assertTrue(model.atEndpoint());
        assertEquals("qwen3:8b at http://localhost:11434", model.describe());
        assertTrue(model.toChatModel() instanceof ChatEndpoint);
    }

    @Test
    void endpointMistakesAreExplained() throws Exception {
        java.nio.file.Files.writeString(home.resolve("ai.json"), """
                {"models": {
                  "both": {"command": ["x"], "endpoint": "http://localhost:11434", "model": "m"},
                  "nomodel": {"endpoint": "http://localhost:11434"},
                  "ftp": {"endpoint": "ftp://host", "model": "m"},
                  "ok": {"endpoint": "http://localhost:11434", "model": "m"}
                }}""");

        AiConfig.Loaded loaded = new AiConfig(home.resolve("ai.json")).read();

        assertEquals(List.of("ok"), loaded.models().stream().map(AiConfig.Model::name).toList());
        assertEquals(3, loaded.problems().size());
        assertTrue(loaded.problems().get(0).contains("either 'command' or 'endpoint'"), loaded.problems().toString());
        assertTrue(loaded.problems().get(1).contains("needs a model name"), loaded.problems().toString());
        assertTrue(loaded.problems().get(2).contains("must look like http://localhost:11434"), loaded.problems().toString());
    }
}
