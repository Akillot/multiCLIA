package core.commands;

import core.app.App;
import core.app.AppRegistry;
import core.ui.input.Suggestion;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class CommandHandlerTest {

    @Test
    void builtInCommandsRegisterWithoutConflicts() {
        assertDoesNotThrow(CommandHandler::createRegistry);
    }

    @Test
    void everyBuiltInCommandIsFoundById() {
        AppRegistry registry = CommandHandler.createRegistry();

        Stream.concat(CommandHandler.SYSTEM_COMMANDS.stream(), CommandHandler.TOOLS.stream())
                .forEach(app -> assertSame(app, registry.find(app.id()).orElseThrow(), "id " + app.id()));
    }

    @Test
    void helpCommandExists() {
        AppRegistry registry = CommandHandler.createRegistry();

        assertTrue(registry.find(CommandHandler.HELP_COMMAND).isPresent());
    }

    @Test
    void registryContainsAllBuiltInsInOrder() {
        AppRegistry registry = CommandHandler.createRegistry();
        int expected = CommandHandler.SYSTEM_COMMANDS.size() + CommandHandler.TOOLS.size();

        assertEquals(expected, registry.all().size());
        App first = registry.all().get(0);
        assertEquals(CommandHandler.HELP_COMMAND, first.id());
    }

    @Test
    void shortcutsAndOldNamesAreGone() {
        AppRegistry registry = CommandHandler.createRegistry();

        for (String old : List.of("h", "q", "n", "cr", "cl", "tran", "tools", "actions", "restart", "crypt", "genqr", "genart")) {
            assertTrue(registry.find(old).isEmpty(), old);
        }
    }

    @Test
    void tabSuggestsCommandsAndActions() {
        var texts = SearchingManager.suggestions(CommandHandler.createRegistry().all()).stream()
                .map(Suggestion::text).toList();

        assertTrue(texts.containsAll(List.of("help", "crypto", "crypto.hash", "apps.list")));
    }
}
