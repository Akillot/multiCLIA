package tools.generate_art;

import core.Page;
import core.app.Action;
import core.app.Param;

import java.util.List;


import static core.ui.configs.DisplayManager.readLine;
import static core.CommandManager.clearAndRestartApp;
import static core.CommandManager.exitPageFormatting;
import static core.ui.configs.AppearanceConfigs.*;
import static core.ui.configs.DisplayManager.clearTerminal;
import static core.ui.configs.DisplayManager.displayLogo;
import static core.ui.configs.TextConfigs.*;
import static java.lang.System.out;

public class AsciiArtGenPage extends Page {

    public AsciiArtGenPage() {
        super("genart", "ASCII art", List.of("art"), "Turn text into an ASCII banner");
    }

    @Override
    public List<Action> actions() {
        return List.of(new Action(
                "banner",
                "ASCII banner from a text",
                List.of(Param.required("text", "Text to draw")),
                args -> BannerGenerator.banner(args.require("text"))));
    }

    private static final String[] ART_ASCII_LOGO = {
            "╔══════════════════════════════════════════════════════════════════════╗",
            "║                                                                      ║",
            "║   █████╗ ███████╗ ██████╗██╗██╗            █████╗ ██████╗ ████████╗  ║",
            "║  ██╔══██╗██╔════╝██╔════╝██║██║           ██╔══██╗██╔══██╗╚══██╔══╝  ║",
            "║  ███████║███████╗██║     ██║██║           ███████║██████╔╝   ██║     ║",
            "║  ██╔══██║╚════██║██║     ██║██║           ██╔══██║██╔══██╗   ██║     ║",
            "║  ██║  ██║███████║╚██████╗██║██║           ██║  ██║██║  ██║   ██║     ║",
            "║  ╚═╝  ╚═╝╚══════╝ ╚═════╝╚═╝╚═╝           ╚═╝  ╚═╝╚═╝  ╚═╝   ╚═╝     ║",
            "║                                                                      ║",
            "╚══════════════════════════════════════════════════════════════════════╝"
    };

    public void displayMenu() {
        marginBorder(1, 2);
        clearTerminal();
        displayLogo(getDefaultTextAlignment(), ART_ASCII_LOGO);
        insertControlChars('n',1);
        generateArt();
    }

    private static void generateArt() {
        while (true) {
            insertControlChars('n', 1);
            out.print(alignment(getDefaultTextAlignment())
                    + getColor(getLayoutColor()) + "Enter text to convert to ASCII banner or click ["
                    + getColor(getMainColor()) + "Enter" + getColor(getLayoutColor()) + "] to quit: ");
            String text = readLine().trim();
            String banner = BannerGenerator.banner(text);

            if(text.isEmpty()){
                exitPageFormatting();
                clearAndRestartApp();
                return;
            }

            insertControlChars('n', 1);
            out.println(banner);
        }
    }
}
