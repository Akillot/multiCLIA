package core.ui.pages;

import core.ui.Navigation;
import core.app.Action;
import core.app.App;
import core.commands.ActionRunner;
import core.commands.CommandHandler;
import core.ui.input.Suggestion;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

import static core.ui.configs.AppearanceConfigs.*;
import static core.ui.configs.DisplayManager.*;
import static core.ui.configs.TextConfigs.*;
import static java.lang.System.out;

public final class AppPage {

    private static final List<String> PAGE_COMMANDS = List.of("clear", "help", "home", "quit");

    private AppPage() {}

    public static void open(App app, Supplier<String> intro) {
        drawPage(app, intro.get());

        ActionRunner runner = new ActionRunner(CommandHandler.registry());
        while (true) {
            displayPrompt();
            String input = readPageCommand(suggestions(app)).trim();

            switch (input.toLowerCase(Locale.ROOT)) {
                case "" -> { }
                case "help" -> drawPage(app, intro.get());
                case "clear" -> clearTerminal();
                case "home" -> {
                    Navigation.get().home();
                    return;
                }
                case "quit" -> {
                    Navigation.get().back();
                    return;
                }
                default -> {
                    try {
                        String call = withAppId(app, input);
                        displayResult(runner.run(call), runner.outputOf(call));
                    } catch (Exception e) {
                        displayError(e);
                    }
                }
            }
        }
    }

    static String withAppId(App app, String input) {
        String prefix = app.id() + ".";
        return input.toLowerCase(Locale.ROOT).startsWith(prefix) ? input : prefix + input;
    }

    static List<Suggestion> suggestions(App app) {
        List<Suggestion> suggestions = new ArrayList<>();
        for (Action action : app.actions()) {
            suggestions.add(new Suggestion(action.name(), action.description(), !action.params().isEmpty()));
        }
        PAGE_COMMANDS.forEach(command -> suggestions.add(Suggestion.command(command)));
        return suggestions;
    }

    private static void drawPage(App app, String intro) {
        PageLogo.clearAndDisplay(app.name());
        for (String line : intro.split("\n")) {
            message(line, getLayoutColor(), getDefaultTextAlignment(), 0, out::print);
        }
        insertControlChars('n', 1);
        for (Action action : app.actions()) {
            displayRow(ActionRunner.signature(action), action.description());
        }
        PAGE_COMMANDS.forEach(command -> displayRow(command, ""));
        insertControlChars('n', 1);
    }
}
