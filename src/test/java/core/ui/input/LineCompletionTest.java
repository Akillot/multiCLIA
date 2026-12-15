package core.ui.input;

import org.jline.utils.AttributedString;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LineCompletionTest {

    private static final Suggestion LIST = new Suggestion("apps.list", "List external apps", false);

    @Test
    void rowIsIndentedAndFillsTheLine() {
        String row = AttributedString.stripAnsi(LineCompletion.row(LIST, 100));

        assertTrue(row.startsWith("  "), row);
        assertTrue(row.strip().matches("apps\\.list {10,}List external apps"), row);
        assertEquals(99, row.length());
    }

    @Test
    void longRowIsCutToTheTerminalWidth() {
        assertEquals(29, AttributedString.stripAnsi(LineCompletion.row(LIST, 30)).length());
    }
}
