package core.app;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public class AppRegistry {

    private final Map<String, App> byId = new LinkedHashMap<>();

    public void register(App app) {
        if (app.id() == null || app.id().isBlank()) {
            throw new IllegalArgumentException("App id must not be blank, got '" + app.id() + "'");
        }

        App owner = byId.putIfAbsent(normalize(app.id()), app);
        if (owner != null) {
            throw new IllegalStateException("Name '" + app.id() + "' is already taken by app '" + owner.id() + "'");
        }
    }

    public void unregister(App app) {
        byId.values().removeIf(registered -> registered == app);
    }

    public Optional<App> find(String input) {
        if (input == null || input.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(byId.get(normalize(input)));
    }

    public List<App> all() {
        return List.copyOf(byId.values());
    }

    private static String normalize(String s) {
        return s.trim().toLowerCase(Locale.ROOT);
    }
}
