package core.app;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AppRegistryTest {

    private AppRegistry registry;
    private App weather;

    private static App app(String id) {
        return new SimpleApp(id, id, "test app", () -> {});
    }

    @BeforeEach
    void setUp() {
        registry = new AppRegistry();
        weather = app("weather");
        registry.register(weather);
    }

    @Test
    void findsAppById() {
        assertSame(weather, registry.find("weather").orElseThrow());
    }

    @Test
    void lookupIgnoresCaseAndSurroundingSpaces() {
        assertSame(weather, registry.find("  WeAtHeR ").orElseThrow());
    }

    @Test
    void registrationIgnoresCaseAndSurroundingSpaces() {
        App time = app(" Time ");
        registry.register(time);

        assertSame(time, registry.find("time").orElseThrow());
    }

    @Test
    void unknownNameIsEmpty() {
        assertTrue(registry.find("pomodoro").isEmpty());
    }

    @Test
    void blankOrNullInputIsEmpty() {
        assertTrue(registry.find("").isEmpty());
        assertTrue(registry.find("   ").isEmpty());
        assertTrue(registry.find(null).isEmpty());
    }

    @Test
    void blankIdIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> registry.register(app("  ")));
    }

    @Test
    void nullIdIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> registry.register(app(null)));
    }

    @Test
    void takenIdIsRejectedAndRegistryStaysUnchanged() {
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> registry.register(app("WEATHER")));

        assertTrue(e.getMessage().contains("already taken"), e.getMessage());
        assertSame(weather, registry.find("weather").orElseThrow());
        assertEquals(List.of(weather), registry.all());
    }

    @Test
    void allKeepsRegistrationOrder() {
        App time = app("time");
        App ai = app("ai");
        registry.register(time);
        registry.register(ai);

        assertEquals(List.of(weather, time, ai), registry.all());
    }

    @Test
    void allIsUnmodifiable() {
        List<App> all = registry.all();

        assertThrows(UnsupportedOperationException.class, () -> all.add(app("x")));
    }
}
