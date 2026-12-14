package tools.translate;

import core.Page;
import core.app.Action;
import core.app.Param;

import java.util.List;

import com.deepl.api.*;
import lombok.Getter;
import lombok.Setter;


import static core.ui.configs.DisplayManager.readLine;
import static core.CommandManager.clearAndRestartApp;
import static core.ui.configs.ApiConfigs.getApiKey;
import static core.CommandManager.exitPageFormatting;
import static core.ui.configs.AppearanceConfigs.*;
import static core.ui.configs.DisplayManager.clearTerminal;
import static core.ui.configs.DisplayManager.displayLogo;
import static core.ui.configs.TextConfigs.*;
import static java.lang.System.out;

public class TranslatePage extends Page {

    public TranslatePage() {
        super("translate", "Translate", List.of("tran"), "Translate text with DeepL");
    }

    @Override
    public List<Action> actions() {
        return List.of(new Action(
                "text",
                "Translate a text with DeepL",
                List.of(Param.required("text", "Text to translate"),
                        Param.required("lang", "Target language, e.g. EN-US or UK")),
                args -> TranslateService.translate(args.require("text"), args.require("lang"))));
    }

    @Setter @Getter
    private static int translatedTextColor = 219;

    private static final String[] TRANSLATE_ASCII_LOGO = {
            "╔════════════════════════════════════════════════════════════════════════════════╗",
            "║                                                                                ║",
            "║  ████████╗██████╗  █████╗ ███╗   ██╗███████╗██╗      █████╗ ████████╗███████╗  ║",
            "║  ╚══██╔══╝██╔══██╗██╔══██╗████╗  ██║██╔════╝██║     ██╔══██╗╚══██╔══╝██╔════╝  ║",
            "║     ██║   ██████╔╝███████║██╔██╗ ██║███████╗██║     ███████║   ██║   █████╗    ║",
            "║     ██║   ██╔══██╗██╔══██║██║╚██╗██║╚════██║██║     ██╔══██║   ██║   ██╔══╝    ║",
            "║     ██║   ██║  ██║██║  ██║██║ ╚████║███████║███████╗██║  ██║   ██║   ███████╗  ║",
            "║     ╚═╝   ╚═╝  ╚═╝╚═╝  ╚═╝╚═╝  ╚═══╝╚══════╝╚══════╝╚═╝  ╚═╝   ╚═╝   ╚══════╝  ║",
            "║                                                                                ║",
            "╚════════════════════════════════════════════════════════════════════════════════╝"
    };

    @Override
    public void displayMenu() {
        if (getApiKey("DEEPL_API_KEY").isEmpty()) {
            insertControlChars('n', 1);
            message("DEEPL_API_KEY is not set" + getColor(getLayoutColor())
                            + ". Add it in settings → api.",
                    getRejectionColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::println);
            return;
        }

        marginBorder(1,2);
        clearTerminal();
        displayLogo(getDefaultTextAlignment(),TRANSLATE_ASCII_LOGO);
        insertControlChars('n',2);

        while (true) {
            out.print(alignment(getDefaultTextAlignment())
                    + getColor(getLayoutColor()) + "Enter text to translate [Enter "
                    + getColor(getMainColor()) + "q" + getColor(getLayoutColor()) + " to quit]: ");

            String textToTranslate = readLine();

            if (textToTranslate.equalsIgnoreCase("q")
                    || textToTranslate.equalsIgnoreCase("quit")) {

                exitPageFormatting();
                clearAndRestartApp();
                break;
            }

            out.print(alignment(getDefaultTextAlignment()) + getColor(getLayoutColor()) + "Enter target language"
                    + " [e.g., '" + getColor(getMainColor()) + "EN-US"
                    + getColor(getLayoutColor()) + "' for English, "
                    + getColor(getMainColor()) + "UK"
                    + getColor(getLayoutColor()) + " for Ukrainian]: ");

            String targetLanguage = readLine().toUpperCase();

            try {
                String translatedText = TranslateService.translate(textToTranslate, targetLanguage);
                message("Translation: " + getColor(translatedTextColor) + translatedText,
                        getLayoutColor(),
                        getDefaultTextAlignment(),
                        getDefaultDelay(),
                        out::println);

            } catch (Exception e) {
                insertControlChars('n', 1);
                message("Translation error: " + e.getMessage(),
                        getLayoutColor(),
                        getDefaultTextAlignment(),
                        getDefaultDelay(),
                        out::println);
            }
        }
    }
}
