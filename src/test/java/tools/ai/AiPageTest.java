package tools.ai;

import core.app.AppRegistry;
import core.commands.ActionRunner;
import core.commands.InputSplitter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Timeout(60)
class AiPageTest {

    @TempDir
    Path home;
    private ActionRunner runner;

    @BeforeEach
    void setUp() {
        AppRegistry registry = new AppRegistry();
        registry.register(new AiPage(new AiConfig(home.resolve(AiConfig.FILE_NAME))));
        runner = new ActionRunner(registry);
    }

    @Test
    void askWithoutModelExplainsHowToAddOne() {
        Exception error = assertThrows(IllegalStateException.class, () -> runner.run("ai.ask hello"));

        assertTrue(error.getMessage().contains(AiPage.ADD_EXAMPLE), error.getMessage());
    }

    @Test
    void addedModelAnswersTheWholeLine() throws Exception {
        String added = runner.run("ai.add fake " + InputSplitter.join(FakeChatCli.command("echo")));

        assertTrue(added.startsWith("Connected fake"), added);
        assertEquals("answer: сколько будет 2+2", runner.run("ai.ask сколько будет 2+2"));
    }

    @Test
    void listUseAndRemove() throws Exception {
        runner.run("ai.add one " + InputSplitter.join(FakeChatCli.command("echo")));
        runner.run("ai.add two " + InputSplitter.join(FakeChatCli.command("args")));

        assertTrue(runner.run("ai.list").contains("one (in use)"));
        assertEquals("Now ai uses two", runner.run("ai.use two"));
        assertEquals("0", runner.run("ai.ask a b c"));
        assertEquals("Removed two. Now ai uses one", runner.run("ai.remove two"));
    }

    @Test
    void bannerIsABoxOfTheGivenWidth() {
        List<String> lines = AiPage.banner("claude", "claude -p --mcp-config " + "x".repeat(100), 40).stream()
                .map(line -> line.replaceAll("\033\\[[0-9;]*m", ""))
                .toList();

        assertEquals(4, lines.size());
        assertTrue(lines.get(0).startsWith("┌─ AI ─"), lines.get(0));
        assertEquals("│ claude" + " ".repeat(30) + " │", lines.get(1));
        assertTrue(lines.get(2).endsWith("… │"), lines.get(2));
        assertTrue(lines.stream().allMatch(line -> line.length() == 40), lines.toString());
    }

    @Test
    void bannerWithoutCommandHasThreeLines() {
        assertEquals(3, AiPage.banner("local", "", 30).size());
    }

    @Test
    void addTakesAnEndpointAndAModel() {
        AiConfig.Model model = AiPage.modelFromWords("local", List.of("--endpoint", "http://localhost:11434", "--model", "qwen3:8b"));

        assertEquals(java.net.URI.create("http://localhost:11434"), model.endpoint());
        assertEquals("qwen3:8b", model.remoteModel());
        assertEquals(List.of("ollama", "run", "x"), AiPage.modelFromWords("o", List.of("ollama", "run", "x")).command());
        assertThrows(IllegalArgumentException.class, () -> AiPage.modelFromWords("l", List.of("--endpoint", "http://x")));
        assertThrows(IllegalArgumentException.class, () -> AiPage.modelFromWords("l", List.of("--endpoint", "http://x", "--name", "m")));
    }
}
