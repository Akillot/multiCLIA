package eval;

import core.app.Action;
import core.app.App;
import core.app.Param;
import core.commands.ActionRunner;
import core.commands.CommandHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

record Catalog(List<Entry> entries) {

    record Entry(String name, String usage, String description, List<Param> params, boolean changes) {

        int required() {
            return (int) params.stream().filter(Param::isRequired).count();
        }

        String line() {
            String details = params.stream().map(p -> p.name() + ": " + p.description()).collect(Collectors.joining("; "));
            return "- " + usage + " — " + description + (details.isEmpty() ? "" : " (" + details + ")");
        }
    }

    private static final Set<String> SKIPPED_APPS = Set.of("ai", "apps", "help", "info", "support", "clear", "home", "quit");
    private static final Set<String> SETTINGS_KEPT = Set.of("memory", "cpu", "java");

    static Catalog builtIn() {
        List<Entry> entries = new ArrayList<>();
        for (App app : CommandHandler.createRegistry().all()) {
            if (SKIPPED_APPS.contains(app.id())) continue;
            for (Action action : app.actions()) {
                if (app.id().equals("settings") && !SETTINGS_KEPT.contains(action.name())) continue;
                entries.add(new Entry(app.id() + "." + action.name(), ActionRunner.usage(app, action),
                        action.description(), action.params(), action.changes()));
            }
        }
        return new Catalog(List.copyOf(entries));
    }

    Optional<Entry> find(String name) {
        return entries.stream().filter(entry -> entry.name().equals(name)).findFirst();
    }

    List<String> names() {
        return entries.stream().map(Entry::name).toList();
    }

    String text() {
        return entries.stream().map(Entry::line).collect(Collectors.joining("\n"));
    }

    String checkArgs(String name, List<String> args) {
        Optional<Entry> entry = find(name);
        if (entry.isEmpty()) return "There is no action '" + name + "'";
        int required = entry.get().required();
        int all = entry.get().params().size();
        if (args.size() < required || args.size() > all) {
            return name + " takes " + (required == all ? required : required + " to " + all)
                    + " arguments: " + entry.get().usage() + ", got " + args.size();
        }
        for (int i = 0; i < required; i++) {
            if (args.get(i) == null || args.get(i).isBlank()) return name + ": argument " + (i + 1) + " is empty";
        }
        return null;
    }
}
