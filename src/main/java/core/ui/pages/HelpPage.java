package core.ui.pages;

import core.app.App;
import core.commands.AppEntries;
import core.commands.CommandHandler;
import core.commands.SearchingManager;
import core.external.AppsApp;
import core.external.ExternalApp;
import core.ui.Navigation;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

import static core.ui.configs.AppearanceConfigs.*;
import static core.ui.configs.DisplayManager.displayError;
import static core.ui.configs.DisplayManager.displayRow;
import static core.ui.configs.TextConfigs.*;
import static java.lang.System.out;

public final class HelpPage {

    private static final int HINT_COLOR = 244;
    private static final String HINT = getColor(HINT_COLOR);

    private HelpPage() {}

    public static void open(List<App> control, List<App> defaultApps, Supplier<List<App>> externalApps) {
        Runnable page = () -> draw(control, defaultApps, externalApps.get());
        Navigation.get().enter(page);

        while (Navigation.get().isInside(page)) {
            String input = SearchingManager.readInput();
            switch (commandId(input)) {
                case "help" -> page.run();
                case "quit" -> Navigation.get().leave(page);
                default -> {
                    try {
                        SearchingManager.execute(input);
                    } catch (Exception e) {
                        displayError(e);
                    }
                }
            }
        }
    }

    static String commandId(String input) {
        if (input.equalsIgnoreCase("n")) return "quit";
        return CommandHandler.registry().find(input).map(App::id).orElse(input.toLowerCase(Locale.ROOT));
    }

    private static void draw(List<App> control, List<App> defaultApps, List<App> externalApps) {
        PageLogo.clearAndDisplay("Help");

        displaySection("CONTROL", "");
        control.stream().filter(app -> !(app instanceof AppsApp)).forEach(HelpPage::displayApp);

        displaySection("DEFAULT APPS", "type a name to open its page, or name.action to run one step");
        defaultApps.forEach(HelpPage::displayApp);

        displaySection("EXTERNAL APPS", "apps you added yourself");
        control.stream().filter(app -> app instanceof AppsApp).forEach(HelpPage::displayApp);
        if (externalApps.isEmpty()) {
            displayRow("none yet", "see apps.list");
        }
        externalApps.forEach(HelpPage::displayApp);

        insertControlChars('n', 1);
        displayHint("Tab completes a command, ↑ repeats an earlier one. Put text with spaces in quotes.");
        displayHint("<name> must be given, [name] can be left out.");
        insertControlChars('n', 1);
    }

    private static void displayApp(App app) {
        if (app instanceof ExternalApp external && !external.isRunning()) {
            displayRow(app.id(), AppEntries.summary(app.description()) + HINT + "  open it to see its actions");
            return;
        }
        displayRow(app.id(), AppEntries.summary(app.description()));
        AppEntries.of(app).forEach(entry -> displayRow("  ." + entry.signature(), entry.description()));
    }

    private static void displaySection(String title, String hint) {
        insertControlChars('n', 1);
        message(title + (hint.isEmpty() ? "" : HINT + "  " + hint),
                getLayoutColor(), getDefaultTextAlignment(), 0, out::print);
    }

    private static void displayHint(String text) {
        message(text, HINT_COLOR, getDefaultTextAlignment(), 0, out::print);
    }
}
