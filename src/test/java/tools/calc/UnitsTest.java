package tools.calc;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UnitsTest {

    @Test
    void temperatures() {
        assertEquals("72 °F = 22.2222 °C", Units.convert("72", "f", "c"));
        assertEquals("100 °C = 212 °F", Units.convert("100", "celsius", "F"));
        assertEquals("0 K = -273.15 °C", Units.convert("0", "K", "°C"));
        assertEquals("That is below absolute zero", assertThrows(IllegalArgumentException.class,
                () -> Units.convert("-500", "c", "k")).getMessage());
    }

    @Test
    void lengthsMassesAndData() {
        assertEquals("5 km = 3.10686 mi", Units.convert("5", "km", "miles"));
        assertEquals("1 lb = 0.453592 kg", Units.convert("1", "pound", "kg"));
        assertEquals("1 GiB = 1073.74 MB", Units.convert("1", "GiB", "MB"));
        assertEquals("1 h = 60 min", Units.convert("1", "hour", "minutes"));
        assertEquals("100 km/h = 62.1371 mph", Units.convert("100", "kmh", "mph"));
        assertEquals("1 ha = 10000 m2", Units.convert("1", "ha", "m^2"));
        assertEquals("2 m = 200 cm", Units.convert("1+1", "m", "cm"));
    }

    @Test
    void mismatchedAndUnknownUnits() {
        assertEquals("Cannot convert mass (kg) to length (m)", assertThrows(IllegalArgumentException.class,
                () -> Units.convert("1", "kg", "m")).getMessage());
        assertTrue(assertThrows(IllegalArgumentException.class, () -> Units.convert("1", "parsec", "m"))
                .getMessage().startsWith("Unknown unit 'parsec'. Known: mm cm m km"));
    }
}
