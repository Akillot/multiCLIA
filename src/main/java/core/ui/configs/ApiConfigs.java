package core.ui.configs;

import io.github.cdimascio.dotenv.Dotenv;

import java.util.Optional;

import static core.CommandManager.apiKeyNames;
import static core.ui.configs.AppearanceConfigs.*;
import static core.ui.configs.TextConfigs.message;
import static java.lang.System.out;

public class ApiConfigs {

    private static Dotenv dotenv = loadDotenv();

    private static Dotenv loadDotenv() {
        return Dotenv.configure().ignoreIfMissing().ignoreIfMalformed().load();
    }

    public static void reloadApiKeys() {
        dotenv = loadDotenv();
    }

    public static void checkApiKeys() {
        message("API Status:", getLayoutColor(), getDefaultTextAlignment(), getDefaultDelay(), out::print);

        for (String name : apiKeyNames) {
            String statusMark;
            boolean present = getApiKey(name).isPresent();

            if (present) {
                statusMark = "[" + getColor(getAcceptanceColor()) + "✓" + getColor(getLayoutColor()) + "]";
            } else {
                statusMark = "[" + getColor(getRejectionColor()) + "✗" + getColor(getLayoutColor()) + "]";
            }

            message(statusMark + " " + name,
                    getLayoutColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::print);
        }
    }

    public static Optional<String> getApiKey(String name) {
        return Optional.ofNullable(dotenv.get(name)).filter(s -> !s.isBlank());
    }
}
