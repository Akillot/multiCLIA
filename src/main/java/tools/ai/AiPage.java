package tools.ai;

import core.Page;

import java.util.List;

import java.util.Random;

import static core.CommandManager.*;
import static core.ui.configs.ApiConfigs.getApiKey;
import static core.ui.configs.AppearanceConfigs.*;
import static core.ui.configs.DisplayManager.*;
import static core.ui.configs.TextConfigs.*;
import static tools.ai.ChatGPTClient.*;
import static java.lang.System.out;

public class AiPage extends Page {

    public AiPage() {
        super("ai", "AI", List.of("a"), "Chat with ChatGPT");
    }

    private String[][] commands = {
            {"Ask", "a"},
            {"Info", "i"},
            {"Clear", "cl"},
            {"Help", "h"},
            {"Quit", "q"}
    };

    private static final String[] AI_ASCII_LOGO = {
            "╔═══════════════╗",
            "║               ║",
            "║   █████╗ ██╗  ║",
            "║  ██╔══██╗██║  ║",
            "║  ███████║██║  ║",
            "║  ██╔══██║██║  ║",
            "║  ██║  ██║██║  ║",
            "║  ╚═╝  ╚═╝╚═╝  ║",
            "║               ║",
            "╚═══════════════╝"
    };

    public void displayMenu() {
        drawPage();

        while (true) {
            slowMotionText(getDefaultDelay(),
                    getSearchingLineAlignment(),
                    false,
                    getColor(getLayoutColor()) + getSearchingArrow(),
                    " ");
            String input = readLine().toLowerCase();

            switch (input) {
                case "ask", "a" -> {
                    if (runChatGpt()) drawPage();
                }
                case "info", "i" -> displayChatGptInfo();
                case "clear", "cl" -> clearTerminal();
                case "help", "h" -> displayListOfCommands(commands);
                case "quit", "q", "exit", "e" -> {
                    exitPageFormatting();
                    clearAndRestartApp();
                    return;
                }
                default -> out.print("");
            }
        }
    }

    private void drawPage() {
        marginBorder(1, 0);
        clearTerminal();
        insertControlChars('n', 2);

        displayLogo(getDefaultTextAlignment(), AI_ASCII_LOGO);
        insertControlChars('n', 1);

        displayListOfCommands(commands);
    }

    @Override
    protected void displayListOfCommands(String[][] commands) {
        super.displayListOfCommands(commands);
    }

    private boolean runChatGpt() {
        if (getApiKey("OPENAI_API_KEY").isEmpty()) {
            insertControlChars('n', 1);
            message("OPENAI_API_KEY is not set" + getColor(getLayoutColor())
                            + ". Add it in settings → api.",
                    getRejectionColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::println);
            return false;
        }

        try {
            while (true) {
                clearTerminal();
                drawEllipse();
                insertControlChars('n', 2);

                out.print(alignment(getDefaultTextAlignment())
                        + getColor(getLayoutColor()) + "Enter prompt [or "
                        + getColor(getMainColor()) + "Enter" + getColor(getLayoutColor()) + " to quit]: ");

                String userMessage = readLine();

                if (userMessage.isEmpty()) {
                    return true;
                }

                String response = sendMessage(userMessage);

                insertControlChars('n', 2);
                slowMotionText(20,
                        getDefaultTextAlignment(),
                        false,
                        getColor(getLayoutColor()) + response, "");

                insertControlChars('n', 1);
                readLine();
                clearTerminal();
            }
        } catch (RuntimeException e) {
            insertControlChars('n', 2);
            message("Error: " + e.getMessage(),
                    getRejectionColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::println);
        }
        return true;
    }

    private static void displayChatGptInfo() {
        try {
            insertControlChars('n', 1);
            message("Model: " + getColor(getMainColor()) + getModel(),
                    getLayoutColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::print);

            message("Max Tokens: " + getColor(getMainColor()) + getMaxTokens(),
                    getLayoutColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(), out::print);

            message("Creativity: " + getColor(getMainColor()) + getTemperature(),
                    getLayoutColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(), out::println);

        } catch (Exception e) {
            insertControlChars('n', 2);
        }
    }

    private static void drawEllipse() {
        double centerY = 10 / 2.0;
        double centerX = 10 / 2.0;
        double radiusY = 10 / 2.0 - 0.5;
        double radiusX = 10 / 2.0 - 0.5;

        Random rand = new Random();

        int[] colorStartNumber = new int[]{17,53,89,125,161,197};
        int pickedColorIndex = rand.nextInt(colorStartNumber.length);
        int pickedColor = colorStartNumber[pickedColorIndex];

        for (int i = 0; i < 10; i++) {
            out.print(alignment(getDefaultTextAlignment() + 4));
            for (int j = 0; j < 10; j++) {
                double normY = (i - centerY) / radiusY;
                double normX = (j - centerX) / radiusX;
                if (normX * normX + normY * normY <= 1.0) {
                    out.print(getRangedRandomBackColor(pickedColor, pickedColor + 35) + "  " + RESET);
                } else out.print("  ");
            }
            insertControlChars('n', 1);
        }
    }
}