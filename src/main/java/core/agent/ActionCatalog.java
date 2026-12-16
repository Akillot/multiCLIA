package core.agent;

import core.app.Action;
import core.app.App;
import core.app.AppRegistry;
import core.app.Param;
import core.commands.ActionRunner;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public record ActionCatalog(List<Entry> entries) {

    public record Entry(String name, String usage, String description, List<Param> params, boolean changes) {

        public int required() {
            return (int) params.stream().filter(Param::isRequired).count();
        }

        public String line() {
            String details = params.stream().map(p -> p.name() + ": " + p.description()).collect(Collectors.joining("; "));
            return "- " + usage + " — " + description + (details.isEmpty() ? "" : " (" + details + ")")
                    + (changes ? " [changes things]" : "");
        }
    }

    private static final Set<String> SKIPPED_APPS = Set.of("ai", "apps", "help", "info", "support", "clear", "home", "quit");
    private static final Set<String> SETTINGS_KEPT = Set.of("memory", "cpu", "java", "appearance", "color", "arrow", "reset-appearance");

    public ActionCatalog {
        entries = List.copyOf(entries);
    }

    public static ActionCatalog of(AppRegistry registry) {
        return of(registry, true);
    }

    public static ActionCatalog builtIn(AppRegistry registry) {
        return of(registry, false);
    }

    private static ActionCatalog of(AppRegistry registry, boolean withExternalApps) {
        List<Entry> entries = new ArrayList<>();
        for (App app : registry.all()) {
            if (SKIPPED_APPS.contains(app.id())) continue;
            if (!withExternalApps && app instanceof core.external.ExternalApp) continue;
            for (Action action : app.actions()) {
                if (app.id().equals("settings") && !SETTINGS_KEPT.contains(action.name())) continue;
                entries.add(new Entry(app.id() + "." + action.name(), ActionRunner.usage(app, action),
                        action.description(), action.params(), action.changes()));
            }
        }
        return new ActionCatalog(entries);
    }

    public Optional<Entry> find(String name) {
        return entries.stream().filter(entry -> entry.name().equals(name)).findFirst();
    }

    public List<String> names() {
        return entries.stream().map(Entry::name).toList();
    }

    public String text() {
        return entries.stream().map(Entry::line).collect(Collectors.joining("\n"));
    }

    public String checkArgs(String name, List<String> args) {
        Optional<Entry> entry = find(name);
        if (entry.isEmpty()) return "There is no action '" + name + "'";
        int required = entry.get().required();
        int all = entry.get().params().size();
        if (args.size() < required || args.size() > all) {
            String count = all == 0 ? "no arguments" : (required == all ? required : required + " to " + all) + (all == 1 ? " argument" : " arguments");
            return name + " takes " + count + ": " + entry.get().usage() + ", got " + args.size();
        }
        for (int i = 0; i < required; i++) {
            if (args.get(i) == null || args.get(i).isBlank()) return name + ": argument " + (i + 1) + " is empty";
        }
        return null;
    }
}
