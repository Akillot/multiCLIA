package core.app;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArgsTest {

    @Test
    void getTreatsBlankValueAsMissing() {
        Args args = new Args(Map.of("city", "   "));
        Optional<String> result = args.get("city");
        assertTrue(result.isEmpty());
    }

    @Test
    void requireThrowsWithNameWhenMissing() {
        Args args = new Args(Map.of());
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> args.require("city"));
        assertTrue(ex.getMessage().contains("Missing required argument 'city'"));
    }

    @Test
    void getReturnsValueWhenPresent() {
        Args args = new Args(Map.of("city", "Kyiv"));
        assertEquals(Optional.of("Kyiv"), args.get("city"));
    }

    @Test
    void getReturnsEmptyWhenMissing() {
        Args args = new Args(Map.of("city", "Kyiv"));
        assertTrue(args.get("zone").isEmpty());
    }

    @Test
    void getKeepsSurroundingSpacesOfNonBlankValue() {
        Args args = new Args(Map.of("text", " hello world "));
        assertEquals(Optional.of(" hello world "), args.get("text"));
    }

    @Test
    void requireReturnsValueWhenPresent() {
        Args args = new Args(Map.of("city", "Kyiv"));
        assertEquals("Kyiv", args.require("city"));
    }

    @Test
    void requireThrowsForBlankValue() {
        Args args = new Args(Map.of("city", "  "));
        assertThrows(IllegalArgumentException.class, () -> args.require("city"));
    }

    @Test
    void laterChangesToSourceMapDoNotAffectArgs() {
        Map<String, String> source = new HashMap<>();
        source.put("city", "Kyiv");
        Args args = new Args(source);

        source.put("city", "Lviv");
        source.put("zone", "Europe/Kyiv");

        assertEquals(Optional.of("Kyiv"), args.get("city"));
        assertTrue(args.get("zone").isEmpty());
    }

    @Test
    void valuesCannotBeModifiedFromOutside() {
        Args args = new Args(Map.of("city", "Kyiv"));
        assertThrows(UnsupportedOperationException.class, () -> args.values().put("city", "Lviv"));
    }

    @Test
    void constructorRejectsNullValue() {
        Map<String, String> source = new HashMap<>();
        source.put("city", null);
        assertThrows(NullPointerException.class, () -> new Args(source));
    }

    @Test
    void requireIntParsesNumber() {
        assertEquals(12, new Args(Map.of("length", " 12 ")).requireInt("length"));
    }

    @Test
    void requireIntNamesArgumentAndBadValue() {
        Args args = new Args(Map.of("length", "twelve"));
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> args.requireInt("length"));
        assertTrue(ex.getMessage().contains("'length'"));
        assertTrue(ex.getMessage().contains("'twelve'"));
    }
}
