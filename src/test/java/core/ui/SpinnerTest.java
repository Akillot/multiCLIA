package core.ui;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpinnerTest {

    @Test
    void animatesWhileOpenAndClearsTheLineWhenClosed() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(bytes, true, StandardCharsets.UTF_8);

        try (Spinner ignored = Spinner.start(out, "  ", "thinking", true)) {
            Thread.sleep(Spinner.FRAME_MILLIS * 3 + Spinner.FRAME_MILLIS / 2);
        }

        String text = bytes.toString(StandardCharsets.UTF_8);
        assertTrue(text.startsWith("\r\033[2K  thinking\r"), text);
        assertTrue(text.contains("\r\033[2K  thinking.\r"), text);
        assertTrue(text.contains("\r\033[2K  thinking..\r"), text);
        assertTrue(text.contains("\r\033[2K  thinking...\r"), text);
        assertTrue(text.endsWith("\r\033[2K"), text);
    }

    @Test
    void printsNothingWhenDisabled() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();

        Spinner.start(new PrintStream(bytes), "", "x", false).close();

        assertEquals("", bytes.toString());
    }
}
