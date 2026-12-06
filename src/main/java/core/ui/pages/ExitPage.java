package core.ui.pages;

import static core.ui.configs.DisplayManager.readLine;
import static core.CommandManager.*;
import static core.ui.configs.AppearanceConfigs.*;
import static core.ui.configs.TextConfigs.*;
import static java.lang.System.out;

public class ExitPage {

    public static void displayExitPage() {
        marginBorder(1, 2);
        message("Exit:",
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::print);

        displayExitPrompt();
    }

    private static void displayExitPrompt() {
        while (true) {
            insertControlChars('n',1);
            displayConfirmation(
                    "Enter", "y", "+", "to exit MultiCLIA and",
                    "n", "-", "to stay in",
                    getAcceptanceColor(),
                    getRejectionColor(),
                    getLayoutColor(),
                    getDefaultTextAlignment()
            );

            message("Are you sure?", getLayoutColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::println);

            out.print(alignment(getDefaultLogoAlignment()) + getColor(getLayoutColor()) + getSearchingArrow() + " ");
            String answer = readLine().trim().toLowerCase();

            switch (answer) {
                case "y", "+" -> {
                    terminateProgram();
                    return;
                }
                case "n", "-" -> {
                    exitPageFormatting();
                    clearAndRestartApp();
                    return;
                }
                default -> { }
            }
        }
    }
}
