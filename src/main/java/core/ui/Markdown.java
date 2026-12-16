package core.ui;

import core.ui.configs.AppearanceConfigs;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Markdown {

    public record Style(String text, String accent, String code) {
        public static final Style PLAIN = new Style("", "", "");
    }

    public static Style terminalStyle() {
        String text = AppearanceConfigs.getColor(TEXT_COLOR);
        return new Style(text, text, AppearanceConfigs.getColor(CODE_COLOR));
    }

    public static final int TEXT_COLOR = 255;
    public static final int CODE_COLOR = 250;
    public static final String BOLD = "\033[1m";
    static final String NOT_BOLD = "\033[22m";
    private static final int BOLD_FLAG = 1;
    private static final int CODE_FLAG = 2;
    private static final String TABLE_GAP = "   ";

    private static final Pattern HEADING = Pattern.compile("#{1,6}\\s+(.*)");
    private static final Pattern BULLET = Pattern.compile("(\\s*)[-*+]\\s+(.*)");
    private static final Pattern NUMBERED = Pattern.compile("(\\s*)(\\d+[.)])\\s+(.*)");
    private static final Pattern QUOTE = Pattern.compile(">\\s?(.*)");
    private static final Pattern RULE = Pattern.compile("(-{3,}|\\*{3,}|_{3,})");
    private static final Pattern TABLE_SEPARATOR = Pattern.compile("\\|?\\s*:?-+:?\\s*(\\|\\s*:?-+:?\\s*)*\\|?");

    private Markdown() {}

    record Styled(String plain, int[] flags) {}

    public static List<String> render(String markdown, int width, Style style) {
        List<String> out = new ArrayList<>();
        String[] lines = markdown.strip().split("\\R", -1);
        boolean inCode = false;

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            String trimmed = line.strip();

            if (trimmed.startsWith("```")) {
                inCode = !inCode;
                continue;
            }
            if (inCode) {
                out.add(style.code() + line);
                continue;
            }
            if (trimmed.startsWith("|")) {
                List<String> table = new ArrayList<>();
                while (i < lines.length && lines[i].strip().startsWith("|")) table.add(lines[i++].strip());
                i--;
                out.addAll(table(table, width, style));
                continue;
            }
            if (trimmed.isEmpty()) {
                out.add("");
                continue;
            }

            Matcher m;
            if ((m = HEADING.matcher(trimmed)).matches()) {
                out.addAll(wrap(inline(m.group(1)), width, style.accent() + BOLD, "", style, BOLD_FLAG));
            } else if (RULE.matcher(trimmed).matches()) {
                out.add(style.accent() + "─".repeat(Math.min(width, 40)));
            } else if ((m = BULLET.matcher(line)).matches()) {
                String indent = m.group(1);
                out.addAll(wrap(inline(m.group(2)), width, indent + style.accent() + "• " + style.text(),
                        indent + "  ", style, 0));
            } else if ((m = NUMBERED.matcher(line)).matches()) {
                String indent = m.group(1);
                String number = m.group(2) + " ";
                out.addAll(wrap(inline(m.group(3)), width, indent + style.accent() + number + style.text(),
                        indent + " ".repeat(number.length()), style, 0));
            } else if ((m = QUOTE.matcher(trimmed)).matches()) {
                out.addAll(wrap(inline(m.group(1)), width, style.accent() + "│ " + style.text(),
                        style.accent() + "│ " + style.text(), style, 0));
            } else {
                String indent = line.substring(0, line.length() - line.stripLeading().length());
                out.addAll(wrap(inline(trimmed), width, indent, indent, style, 0));
            }
        }
        return out;
    }

    static Styled inline(String text) {
        StringBuilder plain = new StringBuilder();
        List<Integer> flags = new ArrayList<>();
        int current = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            boolean inCode = (current & CODE_FLAG) != 0;
            if (c == '`') {
                current ^= CODE_FLAG;
                continue;
            }
            if (!inCode && i + 1 < text.length() && (c == '*' || c == '_') && text.charAt(i + 1) == c) {
                current ^= BOLD_FLAG;
                i++;
                continue;
            }
            plain.append(c);
            flags.add(current);
        }
        return new Styled(plain.toString(), flags.stream().mapToInt(Integer::intValue).toArray());
    }

    static List<String> wrap(Styled text, int width, String firstPrefix, String nextPrefix, Style style, int extraFlags) {
        List<String> lines = new ArrayList<>();
        String plain = text.plain();
        int room = Math.max(10, width - visibleLength(firstPrefix));
        int start = 0;
        boolean first = true;

        while (start < plain.length()) {
            int end = Math.min(plain.length(), start + room);
            if (end < plain.length()) {
                int space = plain.lastIndexOf(' ', end);
                if (space > start) end = space;
            }
            lines.add((first ? firstPrefix : nextPrefix) + paint(text, start, end, style, extraFlags));
            start = end;
            while (start < plain.length() && plain.charAt(start) == ' ') start++;
            first = false;
            room = Math.max(10, width - visibleLength(nextPrefix));
        }
        if (lines.isEmpty()) lines.add(firstPrefix);
        return lines;
    }

    private static String paint(Styled text, int start, int end, Style style, int extraFlags) {
        StringBuilder line = new StringBuilder(extraFlags == 0 ? style.text() : "");
        int previous = extraFlags;
        if ((extraFlags & BOLD_FLAG) != 0) line.append(BOLD);
        for (int i = start; i < end; i++) {
            int flags = text.flags()[i] | extraFlags;
            if (flags != previous) {
                line.append((flags & BOLD_FLAG) != 0 ? BOLD : NOT_BOLD);
                if ((flags & CODE_FLAG) != 0) line.append(style.code());
                else if ((previous & CODE_FLAG) != 0) line.append(extraFlags == 0 ? style.text() : style.accent());
                previous = flags;
            }
            line.append(text.plain().charAt(i));
        }
        if (previous != 0) line.append(NOT_BOLD);
        return line.toString();
    }

    static List<String> table(List<String> rows, int width, Style style) {
        List<List<Styled>> cells = new ArrayList<>();
        for (String row : rows) {
            if (TABLE_SEPARATOR.matcher(row).matches()) continue;
            String inner = row.substring(1, row.endsWith("|") && row.length() > 1 ? row.length() - 1 : row.length());
            List<Styled> parsed = new ArrayList<>();
            for (String cell : inner.split("\\|", -1)) parsed.add(inline(cell.strip()));
            cells.add(parsed);
        }
        if (cells.isEmpty()) return List.of();

        int columns = cells.stream().mapToInt(List::size).max().orElse(0);
        int[] widths = new int[columns];
        for (List<Styled> row : cells) {
            for (int c = 0; c < row.size(); c++) widths[c] = Math.max(widths[c], row.get(c).plain().length());
        }
        int total = TABLE_GAP.length() * (columns - 1);
        for (int w : widths) total += w;

        List<String> out = new ArrayList<>();
        if (total <= width) {
            for (int r = 0; r < cells.size(); r++) {
                StringBuilder line = new StringBuilder();
                for (int c = 0; c < columns; c++) {
                    Styled cell = c < cells.get(r).size() ? cells.get(r).get(c) : inline("");
                    String painted = r == 0
                            ? style.accent() + BOLD + cell.plain() + NOT_BOLD
                            : paint(cell, 0, cell.plain().length(), style, 0);
                    line.append(painted).append(" ".repeat(widths[c] - cell.plain().length()));
                    if (c < columns - 1) line.append(style.text()).append(TABLE_GAP);
                }
                out.add(line.toString().stripTrailing());
                if (r == 0) out.add(style.accent() + "─".repeat(total));
            }
            return out;
        }

        List<Styled> header = cells.get(0);
        for (int r = 1; r < cells.size(); r++) {
            List<Styled> row = cells.get(r);
            for (int c = 0; c < row.size(); c++) {
                String name = c < header.size() ? header.get(c).plain() : "";
                String prefix = c == 0 ? style.accent() + "• " : "  ";
                prefix += name.isBlank() ? style.text() : style.accent() + BOLD + name + NOT_BOLD + style.text() + ": ";
                out.addAll(wrap(row.get(c), width, prefix, "    ", style, 0));
            }
        }
        return out;
    }

    public static int visibleLength(String text) {
        return text.replaceAll("\033\\[[0-9;]*m", "").length();
    }
}
