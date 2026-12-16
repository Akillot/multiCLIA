package core.commands;

import core.app.Action;
import core.app.App;
import core.app.Command;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class AppEntries {

    public record Entry(String name, String signature, String description, boolean needsArguments) {}

    static final int SUMMARY_LENGTH = 80;

    private AppEntries() {}

    public static String summary(String description) {
        String text = description.strip();
        int end = text.length();
        for (String stop : new String[]{". ", "\n"}) {
            int at = text.indexOf(stop);
            if (at >= 0 && at < end) end = stop.equals(". ") ? at + 1 : at;
        }
        text = text.substring(0, end).strip();
        return text.length() <= SUMMARY_LENGTH ? text : text.substring(0, SUMMARY_LENGTH - 1).stripTrailing() + "…";
    }

    public static List<Entry> of(App app) {
        Map<String, Entry> entries = new LinkedHashMap<>();
        for (Command command : app.commands()) {
            entries.putIfAbsent(command.name(), new Entry(command.name(), command.name(), summary(command.description()), false));
        }
        for (Action action : app.actions()) {
            boolean asksItself = entries.containsKey(action.name());
            entries.put(action.name(), new Entry(action.name(),
                    ActionRunner.signature(action, asksItself),
                    summary(action.description()),
                    !asksItself && !action.params().isEmpty()));
        }
        return new ArrayList<>(entries.values());
    }
}
