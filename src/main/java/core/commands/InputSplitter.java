package core.commands;

import java.util.ArrayList;
import java.util.List;

public final class InputSplitter {

    public record Head(List<String> words, String rest) {}

    private InputSplitter() {}

    public static Head splitFirst(String line, int count) {
        List<String> words = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        boolean hasPart = false;
        int i = 0;

        for (; i < line.length() && words.size() < count; i++) {
            char c = line.charAt(i);
            if (c == '"') {
                inQuotes = !inQuotes;
                hasPart = true;
            } else if (Character.isWhitespace(c) && !inQuotes) {
                if (hasPart) {
                    words.add(current.toString());
                    current.setLength(0);
                    hasPart = false;
                }
            } else {
                current.append(c);
                hasPart = true;
            }
        }

        if (words.size() < count) {
            if (inQuotes) throw new IllegalArgumentException("Closing quote \" is missing");
            if (hasPart) words.add(current.toString());
            return new Head(words, "");
        }
        return new Head(words, line.substring(i).strip());
    }

    public static List<String> split(String line) {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        boolean hasPart = false;

        for (char c : line.toCharArray()) {
            if (c == '"') {
                inQuotes = !inQuotes;
                hasPart = true;
            } else if (Character.isWhitespace(c) && !inQuotes) {
                if (hasPart) {
                    parts.add(current.toString());
                    current.setLength(0);
                    hasPart = false;
                }
            } else {
                current.append(c);
                hasPart = true;
            }
        }

        if (inQuotes) {
            throw new IllegalArgumentException("Closing quote \" is missing");
        }
        if (hasPart) {
            parts.add(current.toString());
        }
        return parts;
    }

    public static String join(List<String> words) {
        List<String> parts = new ArrayList<>();
        for (String word : words) {
            boolean needsQuotes = word.isEmpty() || word.chars().anyMatch(Character::isWhitespace);
            parts.add(needsQuotes ? "\"" + word + "\"" : word);
        }
        return String.join(" ", parts);
    }
}
