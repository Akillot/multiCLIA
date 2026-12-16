package core.ui.configs;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ColorTableLabelTest {

    @Test
    void lightCellsGetBlackNumbers() {
        for (int color : List.of(7, 15, 231, 250, 255, 229)) {
            assertEquals(0, AppearanceConfigs.labelColor(color), "color " + color);
        }
    }

    @Test
    void darkCellsKeepTheLayoutColor() {
        for (int color : List.of(0, 1, 4, 16, 21, 27, 63, 207, 232, 240)) {
            assertEquals(AppearanceConfigs.getLayoutColor(), AppearanceConfigs.labelColor(color), "color " + color);
        }
    }

    @Test
    void cubeCellsFromTheSecondHalfOfTheTableGetBlackNumbers() {
        for (int column = 0; column < 6; column++) {
            for (int row = 12; row < 36; row++) {
                int color = 16 + row + column * 36;
                assertEquals(0, AppearanceConfigs.labelColor(color), "color " + color);
            }
        }
    }

    @Test
    void rgbFollowsTheXtermPalette() {
        assertArrayEquals(new int[]{255, 255, 255}, AppearanceConfigs.rgbOf(15));
        assertArrayEquals(new int[]{0, 0, 0}, AppearanceConfigs.rgbOf(16));
        assertArrayEquals(new int[]{255, 255, 255}, AppearanceConfigs.rgbOf(231));
        assertArrayEquals(new int[]{175, 135, 135}, AppearanceConfigs.rgbOf(138));
        assertArrayEquals(new int[]{8, 8, 8}, AppearanceConfigs.rgbOf(232));
        assertArrayEquals(new int[]{238, 238, 238}, AppearanceConfigs.rgbOf(255));
    }
}
