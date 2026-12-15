package core.commands;

import core.app.App;
import core.app.Command;
import core.ui.input.Suggestion;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PageCommandsTest {

    private final ActionRunner runner = new ActionRunner(CommandHandler.createRegistry());

    @Test
    void tabOffersPageCommandsFromTheMainMenu() {
        List<String> texts = SearchingManager.suggestions(CommandHandler.TOOLS).stream()
                .map(Suggestion::text).toList();

        assertTrue(texts.containsAll(List.of("time.timer", "time.calendar", "network.dns", "crypto.encrypt",
                "qr.make", "weather.city", "ai.ask", "terminal.run")));
    }

    @Test
    void pageControlsAreNotOfferedAfterADot() {
        List<String> texts = SearchingManager.suggestions(CommandHandler.TOOLS).stream()
                .map(Suggestion::text).toList();

        for (App app : CommandHandler.TOOLS) {
            for (String control : List.of("clear", "help", "home", "quit")) {
                assertFalse(texts.contains(app.id() + "." + control), app.id() + "." + control);
            }
        }
    }

    @Test
    void eachSuggestionAppearsOnce() {
        List<String> texts = SearchingManager.suggestions(CommandHandler.TOOLS).stream()
                .map(Suggestion::text).toList();

        assertEquals(texts.size(), new HashSet<>(texts).size());
    }

    @Test
    void sameNameAsActionDoesNotAskForArguments() {
        Suggestion hash = SearchingManager.suggestions(CommandHandler.TOOLS).stream()
                .filter(suggestion -> suggestion.text().equals("crypto.hash"))
                .findFirst().orElseThrow();

        assertFalse(hash.takesArguments());
    }

    @Test
    void dotWithoutArgumentsFindsThePageCommand() {
        assertEquals("timer", runner.command("time.timer").map(Command::name).orElseThrow());
        assertEquals("timer", runner.command("TIME.Timer").map(Command::name).orElseThrow());
    }

    @Test
    void argumentsGoToTheAction() {
        assertTrue(runner.command("crypto.hash abc").isEmpty());
        assertTrue(runner.command("time.now Europe/Paris").isEmpty());
    }

    @Test
    void unknownNamesFindNoCommand() {
        assertTrue(runner.command("time.nothing").isEmpty());
        assertTrue(runner.command("nothing.timer").isEmpty());
        assertTrue(runner.command("time.clear").isEmpty());
    }

    @Test
    void pageCommandNamesAreUniqueWithinAnApp() {
        for (App app : CommandHandler.SYSTEM_COMMANDS.stream().filter(a -> !a.commands().isEmpty()).toList()) {
            assertUnique(app);
        }
        CommandHandler.TOOLS.forEach(PageCommandsTest::assertUnique);
    }

    private static void assertUnique(App app) {
        Set<String> names = new HashSet<>();
        for (Command command : app.commands()) {
            assertTrue(names.add(command.name()), app.id() + "." + command.name() + " is used twice");
            assertFalse(List.of("clear", "help", "home", "quit").contains(command.name()), app.id() + "." + command.name());
        }
    }
}
