package core.ui.pages;

import core.AppVersion;
import core.commands.CommandHandler;

import lombok.Getter;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import static core.commands.CommandHandler.HELP_COMMAND;
import static core.commands.SearchingManager.search;
import static core.ui.configs.ApiConfigs.checkApiKeys;
import static core.ui.configs.AppearanceConfigs.*;
import static core.ui.configs.DisplayManager.displayLogo;
import static core.ui.configs.TextConfigs.*;
import static java.lang.System.getProperty;
import static java.lang.System.out;

public class MenuPage {

    @Getter
    private static String dateAndTimeOfProgramLaunching;
    private final static String[] MAIN_LOGO_ASCII = {
            "┏━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┓",
            "┃                                                                                                        ┃",
            "┃                                                                                                        ┃",
            "┃                                                                                                        ┃",
            "┃                    ███╗   ███╗██╗   ██╗██╗  ████████╗██╗ ██████╗██╗     ██╗ █████╗                     ┃",
            "┃                    ████╗ ████║██║   ██║██║  ╚══██╔══╝██║██╔════╝██║     ██║██╔══██╗                    ┃",
            "┃                    ██╔████╔██║██║   ██║██║     ██║   ██║██║     ██║     ██║███████║                    ┃",
            "┃                    ██║╚██╔╝██║██║   ██║██║     ██║   ██║██║     ██║     ██║██╔══██║                    ┃",
            "┃                    ██║ ╚═╝ ██║██║   ██║██║     ██║   ██║██║     ██║     ██║██║  ██║                    ┃",
            "┃                    ██║     ██║╚██████╔╝███████╗██║   ██║╚██████╗███████╗██║██║  ██║                    ┃",
            "┃                    ╚═╝     ╚═╝ ╚═════╝ ╚══════╝╚═╝   ╚═╝ ╚═════╝╚══════╝╚═╝╚═╝  ╚═╝   " + String.format("%-17s", "v." + AppVersion.number()) + "┃",
            "┃                                                                                                        ┃",
            "┃                                    Terminal Tool App | Open-source.                                    ┃",
            "┃                                                                                                        ┃",
            "┃                                                                                                        ┃",
            "┃                                                                                                        ┃",
            "┗━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┛"
    };

    public static void displayMenu() {
        loadConfig();
        displayHeader();
        loadExternalApps();

        while (true) {
            try {
                search();
            } catch (Exception ex) {
                marginBorder(1,1);
                String errorMessage = (ex.getMessage() != null)
                        ? ex.getMessage()
                        : ex.getClass().getSimpleName();
                message("Error: " + errorMessage,
                        getRejectionColor(),
                        getDefaultTextAlignment(),
                        getDefaultDelay(),
                        out::println);
            }
        }
    }

    private static void loadExternalApps() {
        Runtime.getRuntime().addShutdownHook(new Thread(CommandHandler.externalApps()::stopAllNow));
        for (String problem : CommandHandler.externalApps().reloadAll()) {
            message(problem, getRejectionColor(), getDefaultTextAlignment(), 0, out::print);
        }
    }

    public static void displayHeader() {
        insertControlChars('n',1);
        displayLogo(getDefaultTextAlignment() + 4, MAIN_LOGO_ASCII);
        insertControlChars('n',1);

        message("Hi, "
                        + capitalizeMessage(getProperty("user.name"))
                        + getColor(getLayoutColor()) + "!",
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::print);

        getCurrentDate();

        insertControlChars('n',1);
        message("Enter [" + getColor(getMainColor())
                        + HELP_COMMAND + getColor(getLayoutColor()) + "] to see basic commands | sections.",
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),out::println);

        marginBorder(0,1);

        checkApiKeys();
        marginBorder(1,1);
    }

    private static void getCurrentDate(){
        LocalDateTime localTime = LocalDateTime.now();
        DayOfWeek dayOfWeek = localTime.getDayOfWeek();
        if (dateAndTimeOfProgramLaunching == null) {
            DateTimeFormatter myFormatter = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");
            dateAndTimeOfProgramLaunching = localTime.format(myFormatter).toLowerCase();
        }
        message("Current session started: "
                        + getColor(getMainColor()) + capitalizeMessage(String.valueOf(dayOfWeek))
                        + " " + getColor(getLayoutColor()) + dateAndTimeOfProgramLaunching
                        + getColor(getLayoutColor()) + ".",
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::print);
    }
}