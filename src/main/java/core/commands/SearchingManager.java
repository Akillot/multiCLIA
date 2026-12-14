package core.commands;

import core.app.App;
import core.app.AppRegistry;

import java.util.Optional;

import static core.ui.configs.AppearanceConfigs.*;
import static core.ui.configs.DisplayManager.readCommand;
import static core.ui.configs.TextConfigs.*;
import static java.lang.System.out;

public class SearchingManager {
    private static final AppRegistry registry = CommandHandler.registry();
    private static final ActionRunner actionRunner = new ActionRunner(registry);

    public static void search() throws Exception {
        slowMotionText(getDefaultDelay(),
                getSearchingLineAlignment(),
                false,
                getColor(getLayoutColor()) + getSearchingArrow(),
                " ");

        String input = readCommand();
        if (input.isBlank()) return;

        Optional<App> app = registry.find(input);
        if (app.isPresent()) {
            app.get().run();
        } else if (actionRunner.isActionCall(input)) {
            displayResult(actionRunner.run(input));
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

    private static void displayResult(String result) {
        insertControlChars('n', 1);
        if (result.contains("\n")) {
            out.println(getColor(getLayoutColor()) + result + RESET);
            insertControlChars('n', 1);
        } else {
            message(result, getLayoutColor(), getDefaultTextAlignment(), 0, out::println);
        }
    }
}
