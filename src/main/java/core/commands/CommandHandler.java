package core.commands;

import core.CommandManager;
import core.app.Action;
import core.app.App;
import core.app.AppRegistry;
import core.app.SimpleApp;
import core.external.AppManifest;
import core.external.AppsApp;
import core.external.ExternalApp;
import core.external.ExternalApps;
import core.ui.configs.DisplayManager;
import core.ui.pages.AppConsentPrompt;
import core.ui.pages.ExitPage;
import core.ui.pages.InfoPage;
import core.ui.pages.SettingsPage;
import core.ui.pages.SupportPage;
import tools.ai.AiPage;
import tools.cryptography.CryptographyPage;
import tools.generate_art.AsciiArtGenPage;
import tools.network.NetworkPage;
import tools.qr.QrPage;
import tools.terminal_emulation.TerminalPage;
import tools.time.TimePage;
import tools.translate.TranslatePage;
import tools.weather.WeatherPage;

import java.util.ArrayList;
import java.util.List;

import static core.ui.configs.AppearanceConfigs.*;
import static core.ui.configs.TextConfigs.insertControlChars;
import static core.ui.configs.TextConfigs.message;
import static java.lang.System.out;

public final class CommandHandler {

    private CommandHandler() {}

    public static final String HELP_COMMAND = "help";

    public static final List<App> SYSTEM_COMMANDS = List.of(
            new SimpleApp(HELP_COMMAND, "Help", List.of("h"), "List basic commands",
                    () -> DisplayManager.displayAppList("List of basic commands", CommandHandler.SYSTEM_COMMANDS)),
            new SimpleApp("tools", "Tools", List.of("t"), "List available tools",
                    () -> DisplayManager.displayAppList("List of available tools", CommandHandler.toolsWithExternalApps())),
            new SimpleApp("actions", "Actions", List.of("act"), "List actions you can run in one line",
                    CommandHandler::showActions),
            new AppsApp(CommandHandler::externalApps),
            new SimpleApp("info", "Info", List.of("i"), "About MultiCLIA", CommandHandler::showInfo),
            new SimpleApp("restart", "Restart", List.of("r"), "Clear the screen and redraw the menu",
                    CommandManager::clearAndRestartApp),
            new SettingsPage(),
            new SimpleApp("clear", "Clear", List.of("c"), "Clear the screen", DisplayManager::clearTerminal),
            new SimpleApp("support", "Support", List.of("sp"), "Support the project",
                    SupportPage::displaySupportPage),
            new SimpleApp("quit", "Quit", List.of("q"), "Exit MultiCLIA", ExitPage::displayExitPage)
    );

    public static final List<App> TOOLS = List.of(
            new TimePage(),
            new NetworkPage(),
            new CryptographyPage(),
            new TerminalPage(),
            new AiPage(),
            new QrPage(),
            new WeatherPage(),
            new AsciiArtGenPage(),
            new TranslatePage()
    );

    private static final AppRegistry REGISTRY = createRegistry();
    private static final ExternalApps EXTERNAL_APPS =
            new ExternalApps(ExternalApps.defaultHome(), REGISTRY, new AppConsentPrompt(), CommandHandler::showAppTitle);

    public static AppRegistry registry() {
        return REGISTRY;
    }

    public static ExternalApps externalApps() {
        return EXTERNAL_APPS;
    }

    public static AppRegistry createRegistry() {
        AppRegistry registry = new AppRegistry();
        SYSTEM_COMMANDS.forEach(registry::register);
        TOOLS.forEach(registry::register);
        return registry;
    }

    private static void showActions() {
        marginBorder(1, 2);
        message("List of actions, for example: " + getColor(getMainColor()) + "crypt.hash \"hello world\"",
                getLayoutColor(), getDefaultTextAlignment(), getDefaultDelay(), out::println);
        for (App app : REGISTRY.all()) {
            if (app instanceof ExternalApp external && !external.isRunning()) {
                message("·  " + getColor(getMainColor()) + app.id() + getColor(getLayoutColor())
                                + " - not started, type " + app.id() + " to see its actions",
                        getLayoutColor(), getDefaultTextAlignment(), getDefaultDelay(), out::print);
                continue;
            }
            for (Action action : app.actions()) {
                message("·  " + getColor(getMainColor()) + ActionRunner.usage(app, action)
                                + getColor(getLayoutColor()) + " - " + action.description(),
                        getLayoutColor(), getDefaultTextAlignment(), getDefaultDelay(), out::print);
            }
        }
        marginBorder(2, 1);
    }

    private static void showAppTitle(AppManifest manifest) {
        String description = manifest.description().isEmpty() ? "" : " - " + manifest.description();
        insertControlChars('n', 1);
        message(getColor(getMainColor()) + manifest.name() + " " + manifest.version()
                        + getColor(getLayoutColor()) + description,
                getLayoutColor(), getDefaultTextAlignment(), 0, out::print);
    }

    private static List<App> toolsWithExternalApps() {
        List<App> tools = new ArrayList<>(TOOLS);
        tools.addAll(EXTERNAL_APPS.all());
        return tools;
    }

    private static void showInfo() {
        try {
            InfoPage.displayInfoPage();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            message("Error " + getColor(getLayoutColor()) + "displaying this page.",
                    getRejectionColor(), getDefaultTextAlignment(), 0, out::println);
        }
    }
}
