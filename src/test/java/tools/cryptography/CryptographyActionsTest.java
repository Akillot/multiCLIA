package tools.cryptography;

import core.app.Action;
import core.app.Args;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CryptographyActionsTest {

    private final Action hash = action("hash");

    @Test
    void hashReturnsSha256OfText() throws Exception {
        String result = hash.run(new Args(Map.of("text", "abc")));

        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", result);
    }

    @Test
    void hashWithoutTextNamesTheMissingArgument() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> hash.run(new Args(Map.of())));
        assertTrue(ex.getMessage().contains("'text'"));
    }

    @Test
    void hashDeclaresTextAsItsOnlyRequiredParam() {
        assertEquals(1, hash.params().size());
        assertEquals("text", hash.params().get(0).name());
        assertTrue(hash.params().get(0).isRequired());
    }

    private static Action action(String name) {
        return new CryptographyPage().actions().stream()
                .filter(action -> action.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("crypto has no action '" + name + "'"));
    }
}
