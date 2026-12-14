package core.external;

import java.util.regex.Pattern;

public final class PlainText {

    private static final Pattern ESCAPE_SEQUENCE = Pattern.compile(
            "\\x1B\\[[0-?]*[ -/]*[@-~]|\\x1B\\][^\\x07\\x1B]*(\\x07|\\x1B\\\\)?");
    private static final Pattern CONTROL_CHARS = Pattern.compile("[\\p{Cc}\\p{Cf}&&[^\\n\\t\\u200D]]");

    private PlainText() {}

    public static String clean(String text) {
        String withoutEscapes = ESCAPE_SEQUENCE.matcher(text.replace("\r\n", "\n")).replaceAll("");
        return CONTROL_CHARS.matcher(withoutEscapes).replaceAll("");
    }

    public static String singleLine(String text) {
        return clean(text).replaceAll("\\s+", " ").trim();
    }
}
