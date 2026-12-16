package core.ui;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MarkdownTest {

    private static List<String> visible(String markdown, int width) {
        return Markdown.render(markdown, width, Markdown.Style.PLAIN).stream()
                .map(line -> line.replaceAll("\033\\[[0-9;]*m", ""))
                .toList();
    }

    @Test
    void paragraphsWrapAtSpacesAndKeepBlankLines() {
        assertEquals(List.of("one two", "three", "", "four"), visible("one two three\n\nfour", 8));
    }

    @Test
    void longWordsAreSplit() {
        assertEquals(List.of("abcdefghij", "klm"), visible("abcdefghijklm", 10));
    }

    @Test
    void boldMarkersBecomeBoldText() {
        List<String> lines = Markdown.render("a **big** step", 40, Markdown.Style.PLAIN);

        assertEquals(List.of("a big step"), visible("a **big** step", 40));
        assertTrue(lines.get(0).contains(Markdown.BOLD + "big" + Markdown.NOT_BOLD), lines.get(0));
    }

    @Test
    void inlineCodeKeepsItsCharacters() {
        assertEquals(List.of("run x**2 now"), visible("run `x**2` now", 40));
    }

    @Test
    void singleStarsAndUnderscoresStay() {
        assertEquals(List.of("2*3*4 and snake_case"), visible("2*3*4 and snake_case", 40));
    }

    @Test
    void headingsLoseTheirHashes() {
        assertEquals(List.of("Plan", "text"), visible("## Plan\ntext", 40));
    }

    @Test
    void bulletsAndNumbersHangTheirLines() {
        assertEquals(List.of("• item goes", "  on", "1. first", "   second"),
                visible("- item goes on\n1. first second", 11));
    }

    @Test
    void codeBlocksAreNotWrappedAndLoseFences() {
        assertEquals(List.of("before", "  long code line that is not wrapped", "after"),
                visible("before\n```java\n  long code line that is not wrapped\n```\nafter", 10));
    }

    @Test
    void narrowTableIsAligned() {
        assertEquals(List.of("A      B", "────────", "x      1", "long   2"),
                visible("| A | B |\n|---|---|\n| x | 1 |\n| **long** | 2 |", 40));
    }

    @Test
    void wideTableBecomesAList() {
        assertEquals(List.of("• Name: claude", "  What: a model with a long", "    description"),
                visible("| Name | What |\n|---|---|\n| claude | a model with a long description |", 30));
    }

    @Test
    void wideTableWithAnEmptyFirstHeaderShowsNoEmptyName() {
        assertEquals(List.of("• Delivery", "  TCP: guaranteed, lost", "    packets are sent again"),
                visible("|   | TCP |\n|---|---|\n| Delivery | guaranteed, lost packets are sent again |", 30));
    }

    @Test
    void quotesAndRules() {
        assertEquals(List.of("│ said", "───"), visible("> said\n---", 3));
    }
}
