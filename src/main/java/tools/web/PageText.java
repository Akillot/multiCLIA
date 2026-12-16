package tools.web;

import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class PageText {

    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.DOTALL;
    private static final Pattern TITLE = Pattern.compile("<title[^>]*>(.*?)</title>", FLAGS);
    private static final Pattern COMMENTS = Pattern.compile("<!--.*?-->", Pattern.DOTALL);
    private static final Pattern HIDDEN = Pattern.compile(
            "<(script|style|noscript|svg|template|iframe|head|nav|form)\\b[^>]*>.*?</\\1\\s*>", FLAGS);
    private static final Pattern ARTICLE = Pattern.compile("<article\\b[^>]*>(.*)</article\\s*>", FLAGS);
    private static final Pattern MAIN = Pattern.compile("<main\\b[^>]*>(.*)</main\\s*>", FLAGS);
    private static final Pattern BODY = Pattern.compile("<body\\b[^>]*>(.*)", FLAGS);
    private static final Pattern ITEM = Pattern.compile("<li\\b[^>]*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern HEADING = Pattern.compile("</?h[1-6]\\b[^>]*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern BLOCK = Pattern.compile(
            "</?(p|div|br|tr|ul|ol|li|h[1-6]|section|article|header|footer|main|aside|blockquote|pre|table|dd|dt|figure|figcaption|hr)\\b[^>]*>",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern CELL = Pattern.compile("</t[dh]\\s*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern TAG = Pattern.compile("<[^>]*>");
    private static final String BREAK = "\u0001";
    private static final Pattern ENTITY = Pattern.compile("&(#[0-9]{1,7}|#[xX][0-9a-fA-F]{1,6}|[a-zA-Z]{2,8});");
    private static final Map<String, String> NAMED = Map.ofEntries(
            Map.entry("amp", "&"), Map.entry("lt", "<"), Map.entry("gt", ">"), Map.entry("quot", "\""),
            Map.entry("apos", "'"), Map.entry("nbsp", " "), Map.entry("mdash", "—"), Map.entry("ndash", "–"),
            Map.entry("hellip", "…"), Map.entry("laquo", "«"), Map.entry("raquo", "»"), Map.entry("copy", "©"),
            Map.entry("reg", "®"), Map.entry("trade", "™"), Map.entry("rsquo", "’"), Map.entry("lsquo", "‘"),
            Map.entry("rdquo", "”"), Map.entry("ldquo", "“"), Map.entry("middot", "·"), Map.entry("bull", "•"),
            Map.entry("euro", "€"), Map.entry("deg", "°"), Map.entry("times", "×"));

    private PageText() {}

    static String title(String html) {
        Matcher matcher = TITLE.matcher(html);
        return matcher.find() ? clean(decode(TAG.matcher(matcher.group(1)).replaceAll(""))).strip() : "";
    }

    static String text(String html) {
        String withoutComments = COMMENTS.matcher(html).replaceAll("");
        String part = firstGroup(ARTICLE, withoutComments);
        if (part == null) part = firstGroup(MAIN, withoutComments);
        if (part == null) part = firstGroup(BODY, withoutComments);
        if (part == null) part = withoutComments;

        String text = HIDDEN.matcher(part).replaceAll(" ");
        text = ITEM.matcher(text).replaceAll("\n• ");
        text = HEADING.matcher(text).replaceAll("\n" + BREAK + "\n");
        text = CELL.matcher(text).replaceAll(" | ");
        text = BLOCK.matcher(text).replaceAll("\n");
        text = TAG.matcher(text).replaceAll("");
        text = decode(text);

        StringBuilder result = new StringBuilder();
        boolean blank = false;
        for (String line : text.split("\n")) {
            String trimmed = clean(line.replace(BREAK, "")).strip();
            if (line.contains(BREAK)) blank = result.length() > 0;
            while (trimmed.endsWith("|")) trimmed = trimmed.substring(0, trimmed.length() - 1).strip();
            if (trimmed.isEmpty() || trimmed.equals("•")) continue;
            if (blank) result.append('\n');
            result.append(trimmed).append('\n');
            blank = false;
        }
        return result.toString().strip();
    }

    static String decode(String text) {
        Matcher matcher = ENTITY.matcher(text);
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            String entity = matcher.group(1);
            String replacement;
            if (entity.startsWith("#")) {
                boolean hex = entity.length() > 1 && (entity.charAt(1) == 'x' || entity.charAt(1) == 'X');
                int code = Integer.parseInt(entity.substring(hex ? 2 : 1), hex ? 16 : 10);
                replacement = Character.isValidCodePoint(code) && code != 0 ? new String(Character.toChars(code)) : "";
            } else {
                replacement = NAMED.getOrDefault(entity.toLowerCase(Locale.ROOT), matcher.group());
            }
            matcher.appendReplacement(result, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    private static String clean(String line) {
        return line.replace(' ', ' ').replaceAll("[\\t\\x0B\\f\\r ]+", " ");
    }

    private static String firstGroup(Pattern pattern, String html) {
        Matcher matcher = pattern.matcher(html);
        return matcher.find() ? matcher.group(1) : null;
    }
}
