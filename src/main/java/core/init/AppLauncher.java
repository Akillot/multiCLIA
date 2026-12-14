package core.init;

import core.ui.input.ConsoleInput;
import core.ui.pages.MenuPage;

import static core.ui.configs.DisplayManager.clearScreen;
import static core.ui.configs.TextConfigs.insertControlChars;

public class AppLauncher {
    public static void main(String[] args) {
        ConsoleInput.enableLineEditing();
        clearScreen();
        insertControlChars('n',1);
        MenuPage.displayMenu();
    }
}