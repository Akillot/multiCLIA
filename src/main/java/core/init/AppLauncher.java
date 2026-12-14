package core.init;

import core.ui.input.ConsoleInput;
import core.ui.pages.MenuPage;

import static core.ui.configs.DisplayManager.clearTerminal;
import static core.ui.configs.TextConfigs.insertControlChars;

public class AppLauncher {
    public static void main(String[] args) {
        ConsoleInput.enableLineEditing();
        clearTerminal();
        insertControlChars('n',1);
        MenuPage.displayMenu();
    }
}