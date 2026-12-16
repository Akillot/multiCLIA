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

    @Test
    void promptGoesAsLastArgumentAndAnswerIsStripped() throws IOException {
        assertEquals("answer: привет, мир", model("echo").reply("привет, мир"));
    }

    @Test
    void shellCharactersStayInsideOneArgument() throws IOException {
        assertEquals("1", model("args").reply("explain ; echo hacked && ls | wc -l"));
        assertEquals("answer: a \"quoted\" $HOME", model("echo").reply("a \"quoted\" $HOME"));
    }

    @Test
    void stdinIsClosedSoTheCommandDoesNotWait() throws IOException {
        assertEquals("read 0 bytes", model("stdin").reply("hi"));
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
                () -> model("slow", Duration.ofSeconds(2)).reply("hi"));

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
    void nameIsKept() {
        assertEquals("fake", model("echo").name());
    }
}
