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

    @Test
    void splitFirstKeepsTheRestAsTyped() {
        InputSplitter.Head head = InputSplitter.splitFirst("ai.ask  say \"hi\" & more ", 1);

        assertEquals(List.of("ai.ask"), head.words());
        assertEquals("say \"hi\" & more", head.rest());
    }

    @Test
    void splitFirstUnderstandsQuotesInTheFirstWords() {
        InputSplitter.Head head = InputSplitter.splitFirst("\"my app\" x \"y", 1);

        assertEquals(List.of("my app"), head.words());
        assertEquals("x \"y", head.rest());
    }

    @Test
    void splitFirstWithFewerWordsLeavesNoRest() {
        assertEquals(new InputSplitter.Head(List.of("a"), ""), InputSplitter.splitFirst("a", 3));
        assertEquals(new InputSplitter.Head(List.of(), "x y"), InputSplitter.splitFirst("x y", 0));
    }
}
