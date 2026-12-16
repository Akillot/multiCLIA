package core.commands;

import core.app.Action;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ActionOutputTest {

    private final ActionRunner runner = new ActionRunner(CommandHandler.createRegistry());

    @Test
    void actionsAreTextByDefault() {
        assertEquals(Action.Output.TEXT, new Action("x", "", List.of(), args -> "").output());
        assertEquals(Action.Output.TEXT, runner.outputOf("crypto.hash abc"));
    }

    @Test
    void aiAnswersAreMarkdown() {
        assertEquals(Action.Output.MARKDOWN, runner.outputOf("ai.ask what is \"this\"?"));
    }

    @Test
    void onlyActionsThatChangeThingsAreMarked() {
        List<String> changing = new java.util.ArrayList<>();
        for (core.app.App app : CommandHandler.createRegistry().all()) {
            for (Action action : app.actions()) if (action.changes()) changing.add(app.id() + "." + action.name());
        }

        assertEquals(List.of("settings.color", "settings.arrow", "settings.reset-appearance", "apps.add-mcp", "apps.reload", "apps.remove", "ai.add", "ai.use", "ai.remove",
                "files.write", "files.append", "clipboard.copy", "notes.add", "notes.remove", "notify.remind"), changing);
        assertEquals(true, new Action("x", "", List.of(), args -> "").changing().changes());
    }
}
