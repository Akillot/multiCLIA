package core.commands;

import core.app.App;
import core.app.AppRegistry;
import core.app.SimpleApp;
import core.external.AppsApp;
import core.external.ExternalApps;
import core.ui.Navigation;
import core.ui.configs.DisplayManager;
import core.ui.pages.AppPage;
import core.ui.pages.ExitPage;
import core.ui.pages.ExternalAppUi;
import core.ui.pages.HelpPage;
import core.ui.pages.InfoPage;
import core.ui.pages.SettingsPage;
import core.ui.pages.SupportPage;
import tools.ai.AiPage;
import tools.calc.CalcApp;
import tools.clipboard.ClipboardApp;
import tools.files.FilesApp;
import tools.notes.NotesApp;
import tools.notify.NotifyApp;
import tools.web.WebApp;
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
import static core.ui.configs.TextConfigs.message;
import static java.lang.System.out;

public final class CommandHandler {

    private CommandHandler() {}

    public static final String HELP_COMMAND = "help";

    public static final List<App> SYSTEM_COMMANDS = List.of(
            new SimpleApp(HELP_COMMAND, "Help", "All commands, apps and actions",
                    CommandHandler::openHelp),
            new SettingsPage(),
            new AppsApp(CommandHandler::externalApps, AppPage::open),
            new SimpleApp("info", "Info", "About MultiCLIA", CommandHandler::showInfo),
            new SimpleApp("support", "Support", "Support the project",
                    SupportPage::displaySupportPage),
            new SimpleApp("clear", "Clear", "Clear the screen", DisplayManager::clearTerminal),
            new SimpleApp("home", "Home", "Go to the main menu from any page",
                    () -> Navigation.get().home()),
            new SimpleApp("quit", "Quit", "Leave a page, or exit MultiCLIA from the main menu", ExitPage::displayExitPage)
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
            new TranslatePage(),
            new FilesApp(),
            new ClipboardApp(),
            new NotesApp(),
            new NotifyApp(),
            new WebApp(),
            new CalcApp()
    );

    private static final AppRegistry REGISTRY = createRegistry();
    private static final ExternalApps EXTERNAL_APPS =
            new ExternalApps(ExternalApps.defaultHome(), REGISTRY, new ExternalAppUi());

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

    private static void openHelp() {
        HelpPage.open(SYSTEM_COMMANDS, TOOLS, () -> new ArrayList<>(EXTERNAL_APPS.all()));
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
