package core.commands;

import core.app.Action;
import core.app.App;
import core.app.Command;
import core.app.Param;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
}
