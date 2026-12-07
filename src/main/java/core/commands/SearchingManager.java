package core.commands;

import core.app.App;
import core.app.AppRegistry;

import java.util.Optional;

import static core.ui.configs.AppearanceConfigs.*;
import static core.ui.configs.DisplayManager.readLine;
import static core.ui.configs.TextConfigs.*;
import static java.lang.System.out;

public class SearchingManager {
    private static final AppRegistry registry = CommandHandler.createRegistry();

    public static void search() {
        slowMotionText(getDefaultDelay(),
                getSearchingLineAlignment(),
                false,
                getColor(getLayoutColor()) + getSearchingArrow(),
                " ");

        String input = readLine();
        if (input.isBlank()) return;

        Optional<App> app = registry.find(input);
        if (app.isPresent()) {
            app.get().run();
        } else {
            insertControlChars('n', 1);
            message("Unknown command: " + getColor(getMainColor()) + input.trim()
                            + getColor(getLayoutColor()) + ". Type " + getColor(getMainColor())
                            + CommandHandler.HELP_COMMAND + getColor(getLayoutColor()) + " to see commands.",
                    getLayoutColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::println);
        }
    }
}
