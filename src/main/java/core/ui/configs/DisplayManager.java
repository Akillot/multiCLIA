package core.ui.configs;

import core.app.Action;
import core.ui.Markdown;

import core.ui.input.ConsoleInput;
import core.ui.input.Suggestion;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;

import static core.ui.configs.AppearanceConfigs.*;
import static core.ui.configs.TextConfigs.*;

import static java.lang.System.*;

public class DisplayManager {
    private static final int ROW_LEFT_WIDTH = 32;
    private static final String CLEAR_SCROLLBACK = "\033[3J";

    public static String readLine() {
        return orExit(ConsoleInput.readText());
    }

    public static String readCommand(List<Suggestion> suggestions) {
        return orExit(ConsoleInput.readCommand(suggestions));
    }

    public static String readPageCommand(List<Suggestion> suggestions) {
        return orExit(ConsoleInput.readPageCommand(suggestions));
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

    public static void displayRow(String left, String right) {
        message(formatRow(left, right), getLayoutColor(), getDefaultTextAlignment(), 0, out::print);
    }

    public static String formatRow(String left, String right) {
        String padded = left + " ".repeat(Math.max(0, ROW_LEFT_WIDTH - left.length()));
        return "  " + getColor(getMainColor()) + padded + getColor(getLayoutColor()) + "  " + right;
    }

    public static void displayPrompt() {
        slowMotionText(getDefaultDelay(),
                getSearchingLineAlignment(),
                false,
                getColor(getLayoutColor()) + getSearchingArrow(),
                " ");
    }

    public static void displayResult(String result) {
        insertControlChars('n', 1);
        if (result.contains("\n")) {
            out.println(getColor(getLayoutColor()) + indentLines(result, alignment(getDefaultTextAlignment())) + RESET);
            insertControlChars('n', 1);
        } else {
            message(result, getLayoutColor(), getDefaultTextAlignment(), 0, out::println);
        }
    }

    public static void displayResult(String result, Action.Output output) {
        if (result.isEmpty()) return;
        if (output == Action.Output.MARKDOWN) {
            displayMarkdown(result);
        } else {
            displayResult(result);
        }
    }

    public static void displayMarkdown(String markdown) {
        String indent = alignment(getDefaultTextAlignment());
        int width = Math.max(30, contentWidth() - indent.length() - 3);
        insertControlChars('n', 1);
        for (String line : Markdown.render(markdown, width, Markdown.terminalStyle())) {
            out.println(indent + Markdown.terminalStyle().text() + line + RESET);
        }
        insertControlChars('n', 1);
    }

    static String indentLines(String text, String indent) {
        return text.lines()
                .map(line -> line.isBlank() ? "" : indent + line)
                .collect(java.util.stream.Collectors.joining("\n"));
    }

    public static void displayError(Exception error) {
        String text = error.getMessage() != null ? error.getMessage() : error.getClass().getSimpleName();
        insertControlChars('n', 1);
        message("Error: " + text, getRejectionColor(), getDefaultTextAlignment(), getDefaultDelay(), out::println);
    }

    public static void displayUnknownCommand(String input) {
        insertControlChars('n', 1);
        message("Unknown command: " + getColor(getMainColor()) + input.trim()
                        + getColor(getLayoutColor()) + ". Type " + getColor(getMainColor())
                        + "help" + getColor(getLayoutColor()) + " to see commands.",
                getLayoutColor(), getDefaultTextAlignment(), getDefaultDelay(), out::println);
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