package core.ui.pages;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HelpPageTest {

    @Test
    void noLeavesHelp() {
        assertEquals("quit", HelpPage.commandId("n"));
        assertEquals("quit", HelpPage.commandId("N"));
        assertEquals("quit", HelpPage.commandId("quit"));
    }

    @Test
    void otherInputKeepsItsMeaning() {
        assertEquals("help", HelpPage.commandId("HELP"));
        assertEquals("network", HelpPage.commandId("network"));
        assertEquals("crypto.hash abc", HelpPage.commandId("crypto.hash abc"));
    }
}
