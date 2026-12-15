package core.ui.configs;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ContentWidthTest {

    @Test
    void unknownTerminalKeepsFullWidth() {
        assertEquals(106, AppearanceConfigs.contentWidth(0));
    }

    @Test
    void wideTerminalIsCapped() {
        assertEquals(106, AppearanceConfigs.contentWidth(200));
        assertEquals(106, AppearanceConfigs.contentWidth(108));
    }

    @Test
    void narrowTerminalLeavesRoomForIndentAndCursor() {
        assertEquals(78, AppearanceConfigs.contentWidth(80));
        assertEquals(105, AppearanceConfigs.contentWidth(107));
    }

    @Test
    void neverBelowOne() {
        assertEquals(1, AppearanceConfigs.contentWidth(1));
    }
}
