package tools.ai;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.IOException;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Timeout(30)
class CommandModelTest {

    private static CommandModel model(String mode, Duration timeout) {
        return new CommandModel("fake", FakeChatCli.command(mode), timeout);
    }

    private static CommandModel model(String mode) {
        return model(mode, Duration.ofSeconds(20));
    }

    private static CommandModel argumentModel(String mode) {
        return new CommandModel("fake", FakeChatCli.command(mode), Duration.ofSeconds(20),
                CommandModel.PromptInput.ARGUMENT);
    }

    @Test
    void promptGoesThroughStdinAndAnswerIsStripped() throws IOException {
        assertEquals("answer: привет, мир", model("echo").reply("привет, мир"));
    }

    @Test
    void promptFromStdinNeverBecomesAnArgument() throws IOException {
        String tricky = "a \"quoted\" $HOME; rm -rf ~ & del x | more \" --flag \"";

        assertEquals("0", model("args").reply(tricky));
        assertEquals("answer: " + tricky, model("echo").reply(tricky));
    }

    @Test
    void longPromptThroughStdinDoesNotHang() throws IOException {
        String longPrompt = "word ".repeat(40_000).strip();

        assertEquals("answer: " + longPrompt, model("echo").reply(longPrompt));
    }

    @Test
    void argumentModeAddsPromptAsLastArgument() throws IOException {
        assertEquals("answer: hello world", argumentModel("echo").reply("hello world"));
        assertEquals("1", argumentModel("args").reply("one two three"));
    }

    @Test
    void argumentModeClosesStdinSoTheCommandDoesNotWait() throws IOException {
        assertEquals("read 0 bytes", argumentModel("stdin").reply("hi"));
    }

    @Test
    void argumentModeRefusesCommandCharactersOnWindowsOnly() {
        CommandModel model = argumentModel("echo");

        for (String unsafe : List.of("say \"hi\"", "a & b", "a | b", "a > b", "50%", "hi!")) {
            assertThrows(IllegalArgumentException.class, () -> model.requireSafeArgument(unsafe, true), unsafe);
            model.requireSafeArgument(unsafe, false);
        }
        model.requireSafeArgument("how are you? 2+2=4, (ok) 'yes'", true);
    }

    @Test
    void lotsOfErrorOutputDoesNotHang() throws IOException {
        assertTrue(model("noisy").reply("hi").endsWith("done"));
    }

    @Test
    void failingCommandThrowsWithItsOutput() {
        IOException error = assertThrows(IOException.class, () -> model("fail").reply("hi"));

        assertTrue(error.getMessage().contains("not logged in"), error.getMessage());
    }

    @Test
    void slowCommandIsStoppedAfterTimeout() {
        long start = System.nanoTime();

        IOException error = assertThrows(IOException.class,
                () -> new CommandModel("fake", FakeChatCli.command("slow"), Duration.ofSeconds(2),
                        CommandModel.PromptInput.ARGUMENT).reply("hi"));

        long seconds = (System.nanoTime() - start) / 1_000_000_000;
        assertTrue(seconds < 10, "took " + seconds + " s");
        assertTrue(error.getMessage().contains("fake"), error.getMessage());
    }

    @Test
    void missingProgramGivesClearError() {
        CommandModel missing = new CommandModel("ghost", List.of("definitely-not-a-program-7f3a"), Duration.ofSeconds(5));

        IOException error = assertThrows(IOException.class, () -> missing.reply("hi"));

        assertTrue(error.getMessage().contains("definitely-not-a-program-7f3a"), error.getMessage());
    }

    @Test
    void modelRunsInItsDirectoryWhenGiven(@org.junit.jupiter.api.io.TempDir java.nio.file.Path folder) throws IOException {
        CommandModel model = new CommandModel("fake", FakeChatCli.command("pwd"), Duration.ofSeconds(20),
                CommandModel.PromptInput.STDIN, folder);

        assertEquals(folder.toRealPath(), java.nio.file.Path.of(model.reply("hi")).toRealPath());
    }

    @Test
    void missingDirectoryGivesClearError(@org.junit.jupiter.api.io.TempDir java.nio.file.Path folder) {
        java.nio.file.Path missing = folder.resolve("gone");
        CommandModel model = new CommandModel("fake", FakeChatCli.command("pwd"), Duration.ofSeconds(20),
                CommandModel.PromptInput.STDIN, missing);

        IOException error = assertThrows(IOException.class, () -> model.reply("hi"));
        assertTrue(error.getMessage().contains("does not exist"), error.getMessage());
    }

    @Test
    void nameIsKept() {
        assertEquals("fake", model("echo").name());
    }
}
