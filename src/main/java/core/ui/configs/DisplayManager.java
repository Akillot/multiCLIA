package core.ui.configs;

import core.app.App;
import core.ui.input.ConsoleInput;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;

import static core.ui.configs.AppearanceConfigs.*;
import static core.ui.configs.TextConfigs.*;

import static java.lang.System.*;

public class DisplayManager {
    private static final String CLEAR_SCROLLBACK = "\033[3J";

    public static String readLine() {
        return orExit(ConsoleInput.readText());
    }

    public static String readCommand() {
        return orExit(ConsoleInput.readCommand());
    }

    private static String orExit(Optional<String> input) {
        if (input.isEmpty()) {
            out.println();
            exit(0);
        }
        return input.get();
    }

    public static void displayLogo(int alignment, String @NotNull [] logo) {
        String[] colors = getColorsForLogo();

        for (int i = 0; i < logo.length; i++) {
            String coloredText = colors[i % colors.length] + logo[i] + RESET;
            message(coloredText,
                    getLayoutColor(),
                    alignment,
                    getDefaultDelay(),
                    out::print);
        }
    }

    private static String @NotNull [] getColorsForLogo() {
        return new String[]{
                getColor(getLayoutColor()), getColor(getLayoutColor()),
                getColor(getLayoutColor()), getColor(getLayoutColor()),
                getColor(getLayoutColor()), getColor(getLayoutColor()),
        };
    }

    public static void displayAppList(String title, List<App> apps) {
        marginBorder(1,2);
        out.println(alignment(getDefaultTextAlignment())
                + getColor(getLayoutColor()) + title + ": \n"
                + alignment(getDefaultTextAlignment()) + getColor(getMainColor()));

        for (App app : apps) {
            String aliases = app.aliases().isEmpty()
                    ? ""
                    : " [" + getColor(getMainColor()) + String.join(", ", app.aliases())
                            + getColor(getLayoutColor()) + "]";
            message("·  " + app.id() + aliases,
                    getLayoutColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::print);
        }
        marginBorder(2,1);
    }

    public static void clearTerminal() {
        clearScreen();
        out.print(CLEAR_SCROLLBACK);
        out.flush();
    }

    public static void clearScreen() {
        try {
            String operatingSystem = System.getProperty("os.name");
            if (operatingSystem.contains("Windows")) {
                new ProcessBuilder("cmd", "/c", "cls").inheritIO().start().waitFor();
            } else {
                System.out.print("\033[H\033[2J");
                System.out.flush();
            }
        } catch (Exception e) {
            message("Error executing action",
                    getRejectionColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::print);

            message("Status: " + getColor(getRejectionColor()) + "x",
                    getLayoutColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::print);
        }
    }
}