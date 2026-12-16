package core.ui.configs;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class IndentLinesTest {

    @Test
    void everyLineGetsTheIndent() {
        assertEquals("   AI models:\n     claude (in use)",
                DisplayManager.indentLines("AI models:\n  claude (in use)", "   "));
    }

    @Test
    void blankLinesStayEmpty() {
        assertEquals("   a\n\n   b", DisplayManager.indentLines("a\n\nb", "   "));
    }

    @Test
    void windowsLineEndingsAreHandled() {
        assertEquals("  a\n  b", DisplayManager.indentLines("a\r\nb", "  "));
    }
}
