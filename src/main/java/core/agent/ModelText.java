package core.agent;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public final class ModelText {

    private static final Pattern THINK_SWITCH = Pattern.compile("[ \\t]*/(no_)?think\\b");

    private ModelText() {}

    public static String clean(String text) {
        return text == null ? "" : THINK_SWITCH.matcher(text).replaceAll("");
    }

    public static String jsonObject(String reply) {
        String text = reply == null ? "" : reply.strip();
        if (text.startsWith("{")) return text;
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        return start >= 0 && end > start ? text.substring(start, end + 1) : text;
    }

    public static List<String> cleanArgs(List<String> args) {
        List<String> cleaned = new ArrayList<>();
        for (String arg : args) cleaned.add(clean(arg));
        while (!cleaned.isEmpty() && cleaned.get(cleaned.size() - 1).isBlank()) cleaned.remove(cleaned.size() - 1);
        return cleaned;
    }
}
