package core.init;

import core.commands.ActionRunner;
import core.commands.CommandHandler;
import core.ui.input.ConsoleInput;
import core.ui.pages.MenuPage;

import java.io.PrintStream;
import java.util.List;

import static core.ui.configs.DisplayManager.clearScreen;
import static core.ui.configs.TextConfigs.insertControlChars;

public class AppLauncher {
    public static void main(String[] args) {
        ConsoleInput.enableLineEditing();
        if (args.length > 0) {
            System.exit(runOnce(List.of(args)));
        }
        clearScreen();
        insertControlChars('n',1);
        MenuPage.displayMenu();
    }

    private static int runOnce(List<String> args) {
        PrintStream out = System.out;
        CommandHandler.externalApps().reloadAll();
        try {
            return OneShot.run(args, new ActionRunner(CommandHandler.registry()), out, System.err);
        } finally {
            CommandHandler.externalApps().stopAllNow();
        }
    }
}
