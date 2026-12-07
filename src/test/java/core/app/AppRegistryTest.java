package core.app;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AppRegistryTest {

    private AppRegistry registry;
    private App weather;

    private static App app(String id, List<String> aliases) {
        return new SimpleApp(id, id, aliases, "test app", () -> {});
    }

    @BeforeEach
    void setUp() {
        registry = new AppRegistry();
        weather = app("weather", List.of("w", "wt"));
        registry.register(weather);
    }

    @Test
    void findsAppById() {
        assertSame(weather, registry.find("weather").orElseThrow());
    }

    @Test
    void findsAppByEveryAlias() {
        assertSame(weather, registry.find("w").orElseThrow());
        assertSame(weather, registry.find("wt").orElseThrow());
    }

    @Test
    void lookupIgnoresCaseAndSurroundingSpaces() {
        assertSame(weather, registry.find("  WeAtHeR ").orElseThrow());
    }

    @Test
    void registrationIgnoresCaseAndSurroundingSpaces() {
        App time = app(" Time ", List.of("TM"));
        registry.register(time);

        assertSame(time, registry.find("time").orElseThrow());
        assertSame(time, registry.find("tm").orElseThrow());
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
    void appWithoutAliasesIsFoundById() {
        App clock = app("clock", List.of());
        registry.register(clock);

        assertSame(clock, registry.find("clock").orElseThrow());
    }

    @Test
    void blankIdIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> registry.register(app("  ", List.of())));
    }

    @Test
    void blankAliasIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> registry.register(app("time", List.of("   "))));
    }

    @Test
    void nullAliasIsRejected() {
        App broken = new App() {
            public String id() { return "time"; }
            public String name() { return "Time"; }
            public List<String> aliases() { return Arrays.asList("tm", null); }
            public String description() { return ""; }
            public void run() {}
        };

        assertThrows(IllegalArgumentException.class, () -> registry.register(broken));
    }

    @Test
    void aliasTakenByAnotherAppIsRejected() {
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> registry.register(app("wiki", List.of("W"))));

        assertTrue(e.getMessage().contains("weather"), "message should name the owner: " + e.getMessage());
    }

    @Test
    void idEqualToOwnAliasIsAllowed() {
        App time = app("time", List.of("TIME", "tm"));

        assertDoesNotThrow(() -> registry.register(time));
    }

    @Test
    void failedRegistrationLeavesRegistryUnchanged() {
        App conflicting = app("time", List.of("tm", "w"));

        assertThrows(IllegalStateException.class, () -> registry.register(conflicting));

        assertTrue(registry.find("time").isEmpty(), "'time' must not be registered after a failed register");
        assertTrue(registry.find("tm").isEmpty(), "'tm' must not be registered after a failed register");
        assertEquals(List.of(weather), registry.all());
    }

    @Test
    void allKeepsRegistrationOrder() {
        App time = app("time", List.of());
        App ai = app("ai", List.of());
        registry.register(time);
        registry.register(ai);

        assertEquals(List.of(weather, time, ai), registry.all());
    }

    @Test
    void allIsUnmodifiable() {
        List<App> all = registry.all();

        assertThrows(UnsupportedOperationException.class, () -> all.add(app("x", List.of())));
    }
}
