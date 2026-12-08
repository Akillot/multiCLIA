package tools.cryptography;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class CryptoServiceTest {

    @Test
    void sha256OfAbcMatchesKnownVector() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                CryptoService.sha256Hex("abc"));
    }

    @Test
    void sha256OfEmptyStringMatchesKnownVector() {
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
                CryptoService.sha256Hex(""));
    }

    @Test
    void sha256EncodesTextAsUtf8() {
        assertEquals("e58f1e8c55fa105bdd3f40e5037eb0b039b5998d52c05e6cd98878dd2da5cab2",
                CryptoService.sha256Hex("привет"));
    }

    @Test
    void passwordHasRequestedLengthAndOnlyPoolCharacters() {
        for (PasswordLevel level : PasswordLevel.values()) {
            String password = CryptoService.generatePassword(40, level);

            assertEquals(40, password.length());
            for (char c : password.toCharArray()) {
                assertTrue(level.charPool().indexOf(c) >= 0, level + " produced '" + c + "'");
            }
        }
    }

    @Test
    void passwordContainsNoTerminalColorCodes() {
        assertFalse(CryptoService.generatePassword(80, PasswordLevel.EXTRA).contains("\033"));
    }

    @Test
    void passwordLengthBoundariesAreInclusive() {
        assertEquals(1, CryptoService.generatePassword(1, PasswordLevel.LIGHT).length());
        assertEquals(80, CryptoService.generatePassword(80, PasswordLevel.LIGHT).length());
    }

    @Test
    void passwordLengthOutOfRangeIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> CryptoService.generatePassword(0, PasswordLevel.LIGHT));
        assertThrows(IllegalArgumentException.class, () -> CryptoService.generatePassword(81, PasswordLevel.LIGHT));
        assertThrows(IllegalArgumentException.class, () -> CryptoService.generatePassword(-5, PasswordLevel.LIGHT));
    }

    @Test
    void levelParsesNameOrNumberIgnoringCaseAndSpaces() {
        assertEquals(Optional.of(PasswordLevel.STRONG), PasswordLevel.parse("STRONG"));
        assertEquals(Optional.of(PasswordLevel.STRONG), PasswordLevel.parse("3"));
        assertEquals(Optional.of(PasswordLevel.LIGHT), PasswordLevel.parse("  light "));
    }

    @Test
    void unknownLevelIsEmpty() {
        assertTrue(PasswordLevel.parse("ultra").isEmpty());
        assertTrue(PasswordLevel.parse("").isEmpty());
        assertTrue(PasswordLevel.parse(null).isEmpty());
    }
}
