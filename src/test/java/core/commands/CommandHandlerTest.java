package core.commands;

import core.app.App;
import core.app.AppRegistry;
import org.junit.jupiter.api.Test;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class CommandHandlerTest {

    @Test
    void builtInCommandsRegisterWithoutConflicts() {
        assertDoesNotThrow(CommandHandler::createRegistry);
    }

    @Test
    void everyBuiltInCommandIsFoundByIdAndAliases() {
        AppRegistry registry = CommandHandler.createRegistry();

        Stream.concat(CommandHandler.SYSTEM_COMMANDS.stream(), CommandHandler.TOOLS.stream())
                .forEach(app -> {
                    assertSame(app, registry.find(app.id()).orElseThrow(), "id " + app.id());
                    for (String alias : app.aliases()) {
                        assertSame(app, registry.find(alias).orElseThrow(), "alias " + alias);
                    }
                });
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
}
