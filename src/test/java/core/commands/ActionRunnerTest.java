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

    private static final Action ADD = new Action("add", "Name and the rest of the line",
            List.of(Param.required("id", "Name"), Param.rest("command", "Command")),
            args -> args.require("id") + "|" + args.require("command"));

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
        assertEquals("pong", runner.run(" DEMO.PING "));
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
        assertTrue(ActionRunner.isActionCall("crypto.hash abc"));
        assertTrue(ActionRunner.isActionCall("  weather.local  "));
        assertTrue(ActionRunner.isActionCall("crypto.hash \"a.b\""));

        assertFalse(ActionRunner.isActionCall("demo join a"));
        assertFalse(ActionRunner.isActionCall("help"));
        assertFalse(ActionRunner.isActionCall("demo"));
        assertFalse(ActionRunner.isActionCall("help me"));
        assertFalse(ActionRunner.isActionCall("hello..."));
        assertFalse(ActionRunner.isActionCall("hello a.b"));
        assertFalse(ActionRunner.isActionCall("..."));
        assertFalse(ActionRunner.isActionCall("crypto."));
        assertFalse(ActionRunner.isActionCall(".hash"));
    }

    private String errorOf(String line) {
        return assertThrows(IllegalArgumentException.class, () -> runner.run(line)).getMessage();
    }

    @Test
    void restParamTakesAllRemainingWordsAndKeepsQuotedOnes() throws Exception {
        assertEquals("files|npx -y \"my folder\" ~/x", runner.run("demo.add files npx -y \"my folder\" ~/x"));
        assertEquals(List.of("npx", "-y", "my folder", "~/x"),
                InputSplitter.split(runner.run("demo.add files npx -y \"my folder\" ~/x").split("\\|")[1]));
    }

    @Test
    void restParamKeepsTheLineExactlyAsTyped() throws Exception {
        assertEquals("files|say \"hi\" & rm -rf ~ | 50%", runner.run("demo.add files say \"hi\" & rm -rf ~ | 50%"));
        assertEquals("files|what's \"this", runner.run("demo.add  files   what's \"this"));
    }

    @Test
    void wordsFromTheShellAreNotSplitAgain() throws Exception {
        assertEquals("a b+c", runner.run(List.of("demo.join", "a b", "c")));
        assertEquals("files|say \"hi\" & x", runner.run(List.of("demo.add", "files", "say \"hi\" & x")));
        assertEquals("files|npx -y \"my folder\"", runner.run(List.of("demo.add", "files", "npx", "-y", "my folder")));
    }

    @Test
    void restParamWithOneWordIsThatWord() throws Exception {
        assertEquals("files|npx", runner.run("demo.add files npx"));
    }

    @Test
    void restParamIsStillRequired() {
        String message = assertThrows(IllegalArgumentException.class, () -> runner.run("demo.add files")).getMessage();

        assertTrue(message.contains("demo.add <id> <command...>"), message);
    }

    @Test
    void onlyTheLastParamCanBeRest() {
        assertThrows(IllegalArgumentException.class, () -> new Action("x", "x",
                List.of(Param.rest("all", "All"), Param.required("id", "Id")), args -> ""));
    }

    private static class TestApp implements App {
        @Override public String id() { return "demo"; }
        @Override public String name() { return "Demo"; }
        @Override public String description() { return "Test app"; }
        @Override public List<Action> actions() { return List.of(JOIN, PING, FAIL, ADD); }
        @Override public void run() {}
    }
}
