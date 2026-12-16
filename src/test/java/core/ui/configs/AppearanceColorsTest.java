package core.ui.configs;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppearanceColorsTest {

    @Test
    void namesAndCodesBecomeColorCodes() {
        assertEquals(46, AppearanceColors.parse("green"));
        assertEquals(250, AppearanceColors.parse("Light Grey"));
        assertEquals(0, AppearanceColors.parse("0"));
        assertEquals(255, AppearanceColors.parse(" 255 "));
    }

    @Test
    void wrongColorsAndPartsAreRejectedBeforeAnythingIsSaved() {
        Exception color = assertThrows(IllegalArgumentException.class, () -> AppearanceColors.parse("256"));
        assertTrue(color.getMessage().contains("green"), color.getMessage());
        assertThrows(IllegalArgumentException.class, () -> AppearanceColors.parse("-1"));
        assertThrows(IllegalArgumentException.class, () -> AppearanceColors.parse("salmon"));

        Exception part = assertThrows(IllegalArgumentException.class, () -> AppearanceColors.set("border", "green"));
        assertEquals("Unknown part 'border'. Use one of: main, layout, acceptance, rejection", part.getMessage());
        assertThrows(IllegalArgumentException.class, () -> AppearanceColors.setArrow("  "));
        assertThrows(IllegalArgumentException.class, () -> AppearanceColors.setArrow("====>"));
    }
}
