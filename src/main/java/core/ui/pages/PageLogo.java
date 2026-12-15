package core.ui.pages;

import tools.generate_art.BannerGenerator;

import static core.ui.configs.AppearanceConfigs.getDefaultTextAlignment;
import static core.ui.configs.DisplayManager.clearTerminal;
import static core.ui.configs.DisplayManager.displayLogo;
import static core.ui.configs.TextConfigs.insertControlChars;

final class PageLogo {

    private static final int MAX_LETTERS = 11;

    private PageLogo() {}

    static void clearAndDisplay(String name) {
        clearTerminal();
        insertControlChars('n', 2);
        if (fits(name)) {
            displayLogo(getDefaultTextAlignment(), BannerGenerator.banner(name).split("\n"));
            insertControlChars('n', 1);
        }
    }

    static boolean fits(String name) {
        return !name.isBlank() && name.length() <= MAX_LETTERS && BannerGenerator.supports(name);
    }
}
