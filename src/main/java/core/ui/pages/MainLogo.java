package core.ui.pages;

import java.util.ArrayList;
import java.util.List;

final class MainLogo {

    private static final String NAME = "MultiCLIA";
    private static final String TAGLINE = "Terminal Tool App | Open-source.";
    private static final String[] ART = {
            "███╗   ███╗██╗   ██╗██╗  ████████╗██╗ ██████╗██╗     ██╗ █████╗",
            "████╗ ████║██║   ██║██║  ╚══██╔══╝██║██╔════╝██║     ██║██╔══██╗",
            "██╔████╔██║██║   ██║██║     ██║   ██║██║     ██║     ██║███████║",
            "██║╚██╔╝██║██║   ██║██║     ██║   ██║██║     ██║     ██║██╔══██║",
            "██║ ╚═╝ ██║██║   ██║██║     ██║   ██║██║     ██║     ██║██║  ██║",
            "██║     ██║╚██████╔╝███████╗██║   ██║╚██████╗███████╗██║██║  ██║",
            "╚═╝     ╚═╝ ╚═════╝ ╚══════╝╚═╝   ╚═╝ ╚═════╝╚══════╝╚═╝╚═╝  ╚═╝"
    };
    private static final int ART_WIDTH = 64;
    private static final int VERSION_GAP = 3;
    private static final int SIDE_PADDING = 2;

    private MainLogo() {}

    static List<String> lines(int width, String version) {
        int inner = width - 2;
        String versionText = "v." + version;

        if (inner >= ART_WIDTH + 2 * SIDE_PADDING) return big(inner, versionText);
        if (inner >= TAGLINE.length() + 2 * SIDE_PADDING) return compact(inner, versionText);
        return List.of(NAME + " " + versionText, TAGLINE);
    }

    private static List<String> big(int inner, String version) {
        int left = (inner - ART_WIDTH) / 2;
        boolean versionBesideArt = inner - left - ART_WIDTH >= VERSION_GAP + version.length();

        List<String> lines = new ArrayList<>();
        lines.add(top(inner));
        for (int i = 0; i < 3; i++) lines.add(row(inner, ""));
        for (int i = 0; i < ART.length; i++) {
            String art = " ".repeat(left) + pad(ART[i], ART_WIDTH);
            boolean last = i == ART.length - 1;
            lines.add(row(inner, last && versionBesideArt ? art + " ".repeat(VERSION_GAP) + version : art));
        }
        lines.add(row(inner, ""));
        lines.add(row(inner, center(versionBesideArt ? TAGLINE : TAGLINE + "  " + version, inner)));
        for (int i = 0; i < 3; i++) lines.add(row(inner, ""));
        lines.add(bottom(inner));
        return lines;
    }

    private static List<String> compact(int inner, String version) {
        return List.of(
                top(inner),
                row(inner, ""),
                row(inner, center(NAME + "  " + version, inner)),
                row(inner, center(TAGLINE, inner)),
                row(inner, ""),
                bottom(inner));
    }

    private static String top(int inner) {
        return "┏" + "━".repeat(inner) + "┓";
    }

    private static String bottom(int inner) {
        return "┗" + "━".repeat(inner) + "┛";
    }

    private static String row(int inner, String content) {
        return "┃" + pad(content, inner) + "┃";
    }

    private static String center(String text, int width) {
        return " ".repeat(Math.max(0, (width - text.length()) / 2)) + text;
    }

    private static String pad(String text, int width) {
        return text + " ".repeat(Math.max(0, width - text.length()));
    }
}
