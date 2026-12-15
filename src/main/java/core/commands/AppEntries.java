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

    private AppEntries() {}

    public static List<Entry> of(App app) {
        Map<String, Entry> entries = new LinkedHashMap<>();
        for (Command command : app.commands()) {
            entries.putIfAbsent(command.name(), new Entry(command.name(), command.name(), command.description(), false));
        }
        for (Action action : app.actions()) {
            boolean asksItself = entries.containsKey(action.name());
            entries.put(action.name(), new Entry(action.name(),
                    ActionRunner.signature(action, asksItself),
                    action.description(),
                    !asksItself && !action.params().isEmpty()));
        }
        return new ArrayList<>(entries.values());
    }
}
