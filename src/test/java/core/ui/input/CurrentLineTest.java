package core.ui.input;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CurrentLineTest {

    private final ByteArrayOutputStream target = new ByteArrayOutputStream();
    private final CurrentLine line = new CurrentLine(target, StandardCharsets.UTF_8);
    private final PrintStream out = new PrintStream(line, true, StandardCharsets.UTF_8);

    @Test
    void keepsOnlyTextAfterLastLineBreak() {
        out.println("result");
        out.print("  > ");

        assertEquals("  > ", line.text());
    }

    @Test
    void joinsTextPrintedInPiecesIncludingNonLatinLetters() {
        for (char c : "Місто: ".toCharArray()) {
            out.print(c);
        }

        assertEquals("Місто: ", line.text());
    }

    @Test
    void carriageReturnStartsTheLineAgain() {
        out.print("Time left: 10\rTime left: 9");

        assertEquals("Time left: 9", line.text());
    }

    @Test
    void keepsColorsButDropsCursorMovement() {
        out.print("\033[H\033[2J\033[38;5;15m> ");

        assertEquals("\033[38;5;15m> ", line.text());
    }

    @Test
    void clearForgetsTheLineAndOutputIsPassedThrough() {
        out.print("> ");
        line.clear();

        assertEquals("", line.text());
        assertEquals("> ", target.toString(StandardCharsets.UTF_8));
    }

    @Test
    void countsRowsOfLongPrompt() {
        assertEquals(0, ConsoleInput.rowsAbove(0, 80));
        assertEquals(0, ConsoleInput.rowsAbove(80, 80));
        assertEquals(1, ConsoleInput.rowsAbove(81, 80));
        assertEquals(0, ConsoleInput.rowsAbove(50, 0));
    }
}
