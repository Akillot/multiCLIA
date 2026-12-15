package core.ui.pages;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MainLogoTest {

    @Test
    void fullWidthLooksExactlyLikeTheOldLogo() throws IOException {
        try (InputStream in = MainLogoTest.class.getResourceAsStream("/logo/main-106.txt")) {
            assertNotNull(in);
            List<String> expected = List.of(new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\R"));

            assertEquals(expected, MainLogo.lines(106, "4.0.0"));
        }
    }

    @Test
    void boxIsExactlyAsWideAsAsked() {
        for (int width : new int[]{106, 90, 70, 69, 60, 38}) {
            for (String line : MainLogo.lines(width, "5.0.0")) {
                assertEquals(width, line.length(), width + ": " + line);
            }
        }
    }

    @Test
    void bigArtNeedsRoomForItsPadding() {
        assertTrue(MainLogo.lines(70, "5.0.0").get(4).contains("███╗"));
        assertTrue(MainLogo.lines(69, "5.0.0").stream().noneMatch(line -> line.contains("███╗")));
    }

    @Test
    void versionMovesNextToTaglineWhenArtLeavesNoRoom() {
        List<String> lines = MainLogo.lines(70, "5.0.0");

        assertTrue(lines.stream().anyMatch(line -> line.contains("Open-source.  v.5.0.0")));
    }

    @Test
    void narrowWindowGetsCompactBox() {
        List<String> lines = MainLogo.lines(50, "5.0.0");

        assertEquals(6, lines.size());
        assertTrue(lines.get(2).contains("MultiCLIA  v.5.0.0"));
    }

    @Test
    void tinyWindowGetsPlainText() {
        assertEquals(List.of("MultiCLIA v.5.0.0", "Terminal Tool App | Open-source."), MainLogo.lines(37, "5.0.0"));
    }
}
