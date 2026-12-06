package core.commands;

import static core.ui.configs.AppearanceConfigs.*;
import static core.ui.configs.DisplayManager.readLine;
import static core.ui.configs.TextConfigs.slowMotionText;

public class SearchingManager {
    private static final PackageUnifier registry = new PackageUnifier();

    public static void search() {
        slowMotionText(getDefaultDelay(),
                getSearchingLineAlignment(),
                false,
                getColor(getLayoutColor()) + getSearchingArrow(),
                " ");

        String nameOfFunction = readLine().trim().toLowerCase();
        registry.executeCommand(nameOfFunction);
    }
}
