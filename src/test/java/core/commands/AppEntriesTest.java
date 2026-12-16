package core.commands;

import core.app.Action;
import core.app.App;
import core.app.Command;
import core.app.Param;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppEntriesTest {

    private static App app(List<Command> commands, List<Action> actions) {
        return new App() {
            @Override public String id() { return "crypto"; }
            @Override public String name() { return "Crypto"; }
            @Override public String description() { return "test"; }
            @Override public List<Command> commands() { return commands; }
            @Override public List<Action> actions() { return actions; }
            @Override public void run() {}
        };
    }

    private static Action action(String name, Param... params) {
        return new Action(name, name + " action", List.of(params), args -> "ok");
    }

    @Test
    void commandsComeFirstThenActions() {
        App app = app(List.of(Command.of("encrypt", "Encrypt", () -> {})),
                List.of(action("password", Param.required("length", "Length"))));

        List<AppEntries.Entry> entries = AppEntries.of(app);

        assertEquals(List.of(
                new AppEntries.Entry("encrypt", "encrypt", "Encrypt", false),
                new AppEntries.Entry("password", "password <length>", "password action", true)), entries);
    }

    @Test
    void commandWithSameNameMakesActionArgumentsOptional() {
        App app = app(List.of(Command.of("hash", "Ask for a text", () -> {})),
                List.of(action("hash", Param.required("text", "Text"))));

        List<AppEntries.Entry> entries = AppEntries.of(app);

        assertEquals(List.of(new AppEntries.Entry("hash", "hash [text]", "hash action", false)), entries);
    }

    @Test
    void appWithoutCommandsAndActionsHasNoEntries() {
        assertEquals(List.of(), AppEntries.of(app(List.of(), List.of())));
    }

    @Test
    void summaryKeepsFirstSentenceOnly() {
        assertEquals("Read the complete contents of a file.",
                AppEntries.summary("Read the complete contents of a file. Handles various encodings."));
        assertEquals("First line", AppEntries.summary("First line\nSecond line"));
    }

    @Test
    void shortDescriptionsStayAsTheyAre() {
        assertEquals("SHA-256 hash of a text", AppEntries.summary("SHA-256 hash of a text"));
        assertEquals("Version 1.2 is here", AppEntries.summary("Version 1.2 is here"));
        assertEquals("", AppEntries.summary("  "));
    }

    @Test
    void longSentenceIsCutWithEllipsis() {
        String summary = AppEntries.summary("x".repeat(200));

        assertEquals(AppEntries.SUMMARY_LENGTH, summary.length());
        assertTrue(summary.endsWith("…"));
    }
}
