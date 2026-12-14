package core.app;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public class AppRegistry {

    private final Map<String, App> byName = new HashMap<>();
    private final List<App> apps = new ArrayList<>();

    public void register(App app) {
        List<String> names = new ArrayList<>();
        names.add(app.id());
        names.addAll(app.aliases());

        Set<String> normalized = new LinkedHashSet<>();
        for (String raw : names) {
            if (raw == null || raw.isBlank()) {
                throw new IllegalArgumentException(
                        "App '" + app.id() + "': id and aliases must not be blank, got '" + raw + "'");
            }
            normalized.add(normalize(raw));
        }

        for (String name : normalized) {
            App owner = byName.get(name);
            if (owner != null) {
                throw new IllegalStateException(
                        "App '" + app.id() + "': name '" + name + "' is already taken by app '" + owner.id() + "'");
            }
        }

        for (String name : normalized) {
            byName.put(name, app);
        }
        apps.add(app);
    }

    public void unregister(App app) {
        byName.values().removeIf(registered -> registered == app);
        apps.removeIf(registered -> registered == app);
    }

    public Optional<App> find(String input) {
        if (input == null || input.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(byName.get(normalize(input)));
    }

    public List<App> all() {
        return List.copyOf(apps);
    }

    private static String normalize(String s) {
        return s.trim().toLowerCase(Locale.ROOT);
    }
}
