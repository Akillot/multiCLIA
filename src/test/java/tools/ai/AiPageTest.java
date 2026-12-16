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
    void wrapKeepsLinesIndentsAndBreaksLongWords() {
        assertEquals(List.of("one two", "three", "", "  - item", "  goes", "abcdefgh"),
                AiPage.wrap("one two three\n\n  - item goes\nabcdefgh", 8));
        assertEquals(List.of("ab", "abcde", "fgh c"), AiPage.wrap("ab abcdefgh c", 5));
    }
}
