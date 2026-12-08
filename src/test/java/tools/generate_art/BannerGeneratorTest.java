package tools.generate_art;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BannerGeneratorTest {

    @Test
    void lowercaseAndUppercaseGiveTheSameBanner() {
        assertEquals(BannerGenerator.banner("HI"), BannerGenerator.banner("hi"));
    }

    @Test
    void bannerHasFrameAroundLetterRows() {
        int letterHeight = LettersDictionary.BLOCK_LETTERS.get('A').length;

        String[] lines = BannerGenerator.banner("A").split("\n");

        assertEquals(letterHeight + 4, lines.length);
        assertTrue(lines[0].startsWith("╔"));
        assertTrue(lines[lines.length - 1].startsWith("╚"));
    }

    @Test
    void allLinesHaveTheSameWidth() {
        String[] lines = BannerGenerator.banner("MultiCLIA").split("\n");

        for (String line : lines) {
            assertEquals(lines[0].length(), line.length(), "line: " + line);
        }
    }

    @Test
    void unknownCharactersDoNotFail() {
        assertDoesNotThrow(() -> BannerGenerator.banner("ü€"));
    }
}
