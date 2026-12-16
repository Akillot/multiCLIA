package core.ui.configs;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

public final class AppearanceColors {

    public static final Map<String, Integer> NAMED = namedColors();
    public static final List<String> PARTS = List.of("main", "layout", "acceptance", "rejection");

    private AppearanceColors() {}

    private static Map<String, Integer> namedColors() {
        Map<String, Integer> colors = new LinkedHashMap<>();
        colors.put("black", 16);
        colors.put("white", 15);
        colors.put("gray", 245);
        colors.put("lightgray", 250);
        colors.put("red", 160);
        colors.put("orange", 208);
        colors.put("yellow", 220);
        colors.put("green", 46);
        colors.put("lime", 118);
        colors.put("teal", 30);
        colors.put("cyan", 51);
        colors.put("blue", 33);
        colors.put("navy", 18);
        colors.put("purple", 129);
        colors.put("violet", 147);
        colors.put("lavender", 183);
        colors.put("pink", 219);
        colors.put("magenta", 201);
        colors.put("brown", 130);
        return colors;
    }

    public static int parse(String color) {
        String key = color.strip().toLowerCase(Locale.ROOT).replace(" ", "").replace("-", "").replace("grey", "gray");
        Integer named = NAMED.get(key);
        if (named != null) return named;
        try {
            int code = Integer.parseInt(color.strip());
            if (code >= 0 && code <= 255) return code;
        } catch (NumberFormatException ignored) {
        }
        throw new IllegalArgumentException("Unknown color '" + color + "'. Use a code 0-255 or one of: "
                + String.join(", ", NAMED.keySet()));
    }

    public static String set(String part, String color) {
        int code = parse(color);
        IntConsumer setter = switch (part.strip().toLowerCase(Locale.ROOT)) {
            case "main" -> value -> AppearanceConfigs.config.mainColor = value;
            case "layout" -> value -> AppearanceConfigs.config.layoutColor = value;
            case "acceptance" -> value -> AppearanceConfigs.config.acceptanceColor = value;
            case "rejection" -> value -> AppearanceConfigs.config.rejectionColor = value;
            default -> throw new IllegalArgumentException("Unknown part '" + part + "'. Use one of: " + String.join(", ", PARTS));
        };
        setter.accept(code);
        AppearanceConfigs.saveConfig();
        return "The " + part.strip().toLowerCase(Locale.ROOT) + " color is now " + code;
    }

    public static String setArrow(String symbol) {
        String arrow = symbol.strip();
        if (arrow.isEmpty() || arrow.codePointCount(0, arrow.length()) > 3) {
            throw new IllegalArgumentException("The prompt symbol must be 1 to 3 characters, e.g. ❯ ➜ λ ▸");
        }
        AppearanceConfigs.config.searchingArrow = arrow + " ";
        AppearanceConfigs.saveConfig();
        return "The prompt symbol is now " + arrow;
    }

    public static String reset() {
        AppearanceConfigs.setDefaultValues();
        AppearanceConfigs.saveConfig();
        return "The default appearance is back: " + describe();
    }

    public static String describe() {
        Map<String, IntSupplier> parts = new LinkedHashMap<>();
        parts.put("main", AppearanceConfigs::getMainColor);
        parts.put("layout", AppearanceConfigs::getLayoutColor);
        parts.put("acceptance", AppearanceConfigs::getAcceptanceColor);
        parts.put("rejection", AppearanceConfigs::getRejectionColor);
        StringBuilder text = new StringBuilder();
        parts.forEach((name, value) -> text.append(text.isEmpty() ? "" : ", ").append(name).append(' ').append(value.getAsInt()));
        text.append(", prompt symbol ").append(AppearanceConfigs.getSearchingArrow().strip());
        return text.toString();
    }
}
