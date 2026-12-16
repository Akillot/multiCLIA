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
}
