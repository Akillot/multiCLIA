package core.commands;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InputSplitterTest {

    @Test
    void splitsBySpaces() {
        assertEquals(List.of("crypto.password", "12", "strong"), InputSplitter.split("crypto.password 12 strong"));
    }

    @Test
    void keepsQuotedTextTogether() {
        assertEquals(List.of("crypto.hash", "hello  world"), InputSplitter.split("crypto.hash \"hello  world\""));
    }

    @Test
    void ignoresRepeatedAndSurroundingWhitespace() {
        assertEquals(List.of("a", "b"), InputSplitter.split("  a \t  b  "));
    }

    @Test
    void emptyQuotesKeepTheirPosition() {
        assertEquals(List.of("translate.text", "", "UK"), InputSplitter.split("translate.text \"\" UK"));
    }

    @Test
    void keepsApostrophes() {
        assertEquals(List.of("it's", "ok"), InputSplitter.split("it's ok"));
    }

    @Test
    void blankLineHasNoParts() {
        assertEquals(List.of(), InputSplitter.split("   "));
    }

    @Test
    void rejectsUnclosedQuote() {
        assertThrows(IllegalArgumentException.class, () -> InputSplitter.split("crypto.hash \"hello"));
    }
}
