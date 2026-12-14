package core.commands;

import core.app.Action;
import core.app.App;
import core.app.AppRegistry;
import core.app.Param;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ActionRunnerTest {

    private static final Action JOIN = new Action("join", "Joins two texts",
            List.of(Param.required("first", "First text"), Param.optional("second", "Second text")),
            args -> args.require("first") + "+" + args.get("second").orElse("none"));
    private static final Action PING = new Action("ping", "Says pong", List.of(), args -> "pong");
    private static final Action FAIL = new Action("fail", "Always fails", List.of(), args -> {
        throw new IOException("no network");
    });

    private ActionRunner runner;

    @BeforeEach
    void setUp() {
        AppRegistry registry = new AppRegistry();
        registry.register(new TestApp());
        runner = new ActionRunner(registry);
    }

    @Test
    void bindsArgumentsInDeclaredOrder() throws Exception {
        assertEquals("a b+c", runner.run("demo.join \"a b\" c"));
    }

    @Test
    void optionalArgumentCanBeOmitted() throws Exception {
        assertEquals("a+none", runner.run("demo.join a"));
    }

    @Test
    void findsAppByAliasAndIgnoresCase() throws Exception {
        assertEquals("pong", runner.run(" D.PING "));
    }

    @Test
    void actionCanBeWrittenWithSpaceInsteadOfDot() throws Exception {
        assertEquals("a b+none", runner.run("demo join \"a b\""));
        assertEquals("pong", runner.run("d ping"));
    }

    @Test
    void missingRequiredArgumentShowsUsage() {
        String message = errorOf("demo.join");
        assertTrue(message.contains("'first'"), message);
        assertTrue(message.contains("demo.join <first> [second]"), message);
    }

    @Test
    void emptyRequiredArgumentCountsAsMissing() {
        assertTrue(errorOf("demo.join \"\" b").contains("'first'"));
    }

    @Test
    void tooManyArgumentsShowUsageAndQuotesHint() {
        String message = errorOf("demo.join a b c");
        assertTrue(message.contains("demo.join <first> [second]"), message);
        assertTrue(message.contains("quotes"), message);
    }

    @Test
    void unknownAppAndUnknownActionAreNamed() {
        assertTrue(errorOf("nope.join a").contains("'nope'"));
        assertTrue(errorOf("demo.nope").contains("'nope'"));
    }

    @Test
    void actionFailureReachesTheCaller() {
        assertEquals("no network", assertThrows(IOException.class, () -> runner.run("demo.fail")).getMessage());
    }

    @Test
    void recognizesActionCalls() {
        assertTrue(runner.isActionCall("crypt.hash abc"));
        assertTrue(runner.isActionCall("  weather.local  "));
        assertTrue(runner.isActionCall("crypt.hash \"a.b\""));

        assertTrue(runner.isActionCall("demo join a"));
        assertTrue(runner.isActionCall("d nope"));

        assertFalse(runner.isActionCall("help"));
        assertFalse(runner.isActionCall("demo"));
        assertFalse(runner.isActionCall("help me"));
        assertFalse(runner.isActionCall("hello..."));
        assertFalse(runner.isActionCall("hello a.b"));
        assertFalse(runner.isActionCall("..."));
        assertFalse(runner.isActionCall("crypt."));
        assertFalse(runner.isActionCall(".hash"));
    }

    private String errorOf(String line) {
        return assertThrows(IllegalArgumentException.class, () -> runner.run(line)).getMessage();
    }

    private static class TestApp implements App {
        @Override public String id() { return "demo"; }
        @Override public String name() { return "Demo"; }
        @Override public List<String> aliases() { return List.of("d"); }
        @Override public String description() { return "Test app"; }
        @Override public List<Action> actions() { return List.of(JOIN, PING, FAIL); }
        @Override public void run() {}
    }
}
