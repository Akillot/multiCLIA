package core;

import core.ui.input.Suggestion;
import org.junit.jupiter.api.Test;
import tools.cryptography.CryptographyPage;

import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PageSuggestionsTest {

    private final List<Suggestion> suggestions = ((Page) new CryptographyPage()).suggestions();

    private Suggestion find(String text) {
        return suggestions.stream().filter(s -> s.text().equals(text)).findFirst()
                .orElseThrow(() -> new AssertionError(text + " is not offered"));
    }

    @Test
    void ownCommandsComeFirstWithoutMark() {
        assertEquals("encrypt", suggestions.get(0).text());
        assertFalse(find("hash").description().startsWith(Page.OTHER_APP));
        assertFalse(find("quit").description().startsWith(Page.OTHER_APP));
    }

    @Test
    void otherAppsAreMarked() {
        assertTrue(find("weather").description().startsWith(Page.OTHER_APP));
        assertTrue(find("weather.city").description().startsWith(Page.OTHER_APP));
        assertTrue(find("time.timer").description().startsWith(Page.OTHER_APP));
    }

    @Test
    void ownAppIsNotOfferedAgainWithDot() {
        assertTrue(suggestions.stream().noneMatch(s -> s.text().equals("crypto")));
        assertTrue(suggestions.stream().noneMatch(s -> s.text().startsWith("crypto.")));
    }

    @Test
    void menuWordsThatThePageHasAreNotRepeated() {
        List<String> texts = suggestions.stream().map(Suggestion::text).toList();

        assertEquals(texts.size(), new HashSet<>(texts).size());
        assertEquals("Show this page again", find("help").description());
    }
}
