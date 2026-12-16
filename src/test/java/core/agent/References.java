package core.agent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class References {

    public static final Pattern NAME = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");
    private static final Pattern REFERENCE = Pattern.compile("\\$\\$|\\$([A-Za-z_][A-Za-z0-9_]*)(?:\\.([A-Za-z_][A-Za-z0-9_]*))?");
    private static final Pattern CONDITION = Pattern.compile("\\$([A-Za-z_][A-Za-z0-9_]*)\\s*(!=|=)\\s*(.+)");

    public record Reference(String name, String field) {}

    @FunctionalInterface
    public interface FieldReader {
        String read(String name, String field) throws Exception;
    }

    public record Condition(String name, boolean equals, String value) {

        public boolean holds(String answer) {
            boolean same = normalize(answer).equals(normalize(value));
            return equals == same;
        }

        private static String normalize(String text) {
            return text.strip().replaceAll("^[\"'«]+|[\"'».!]+$", "").strip().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private References() {}

    public static List<Reference> in(String text) {
        List<Reference> found = new ArrayList<>();
        Matcher matcher = REFERENCE.matcher(text);
        while (matcher.find()) {
            if (matcher.group(1) != null) found.add(new Reference(matcher.group(1), matcher.group(2)));
        }
        return found;
    }

    public static String fill(String text, Map<String, String> values) {
        try {
            return fill(text, values, (name, field) -> {
                throw new IllegalStateException("$" + name + "." + field + " needs a model to read the field");
            });
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException(e.getMessage(), e);
        }
    }

    public static String fill(String text, Map<String, String> values, FieldReader fields) throws Exception {
        Matcher matcher = REFERENCE.matcher(text);
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            String replacement;
            if (matcher.group(1) == null) {
                replacement = "$";
            } else {
                String value = values.get(matcher.group(1));
                if (value == null) throw new IllegalStateException("$" + matcher.group(1) + " has no value");
                replacement = matcher.group(2) == null ? value : fields.read(matcher.group(1), matcher.group(2));
            }
            matcher.appendReplacement(result, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    public static Condition condition(String text) {
        Matcher matcher = CONDITION.matcher(text.strip());
        if (!matcher.matches()) {
            throw new IllegalArgumentException("\"when\" must look like \"$name = value\" or \"$name != value\", got \"" + text + "\"");
        }
        return new Condition(matcher.group(1), matcher.group(2).equals("="), matcher.group(3).strip());
    }
}
