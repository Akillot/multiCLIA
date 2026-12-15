package core.ui.pages;

import core.ui.input.Suggestion;
import org.junit.jupiter.api.Test;
import tools.cryptography.CryptographyPage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppPageTest {

    @Test
    void actionCanBeTypedWithOrWithoutAppId() {
        CryptographyPage crypto = new CryptographyPage();

        assertEquals("crypto.hash abc", AppPage.withAppId(crypto, "hash abc"));
        assertEquals("crypto.hash abc", AppPage.withAppId(crypto, "crypto.hash abc"));
        assertEquals("Crypto.Hash ABC", AppPage.withAppId(crypto, "Crypto.Hash ABC"));
    }

    @Test
    void suggestsActionsAndPageCommands() {
        assertEquals(java.util.List.of("hash", "password", "clear", "help", "home", "quit"),
                AppPage.suggestions(new CryptographyPage()).stream().map(Suggestion::text).toList());
    }

    @Test
    void logoIsUsedOnlyForShortLatinNames() {
        assertTrue(PageLogo.fits("Dice"));
        assertFalse(PageLogo.fits("Нотатки"));
        assertFalse(PageLogo.fits("A very long application name"));
        assertFalse(PageLogo.fits(" "));
    }
}
