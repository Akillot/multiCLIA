package core.commands;

import core.app.Action;
import core.app.App;
import core.app.AppRegistry;
import core.app.Args;
import core.app.Param;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

public final class ActionRunner {

    private static final Pattern ACTION_CALL = Pattern.compile("[^\\s.\"]+\\.[^\\s.\"][^\\s\"]*(\\s.*)?");

    private final AppRegistry registry;

    public ActionRunner(AppRegistry registry) {
        this.registry = registry;
    }

    public boolean isActionCall(String line) {
        String trimmed = line.trim();
        if (ACTION_CALL.matcher(trimmed).matches()) return true;

        String[] words = trimmed.split("\\s+", 2);
        return words.length == 2 && registry.find(words[0])
                .filter(app -> !app.actions().isEmpty())
                .isPresent();
    }

    public String run(String line) throws Exception {
        List<String> parts = InputSplitter.split(line);
        String[] path = parts.get(0).split("\\.", 2);
        boolean dotted = path.length == 2;
        String actionName = dotted ? path[1] : parts.get(1);
        List<String> values = parts.subList(dotted ? 1 : 2, parts.size());

        App app = registry.find(path[0]).orElseThrow(() ->
                new IllegalArgumentException("Unknown app '" + path[0] + "'. Type actions to see what you can run"));
        Action action = findAction(app, actionName);

        return action.run(bind(app, action, values));
    }

    public static String usage(App app, Action action) {
        StringBuilder usage = new StringBuilder(app.id()).append('.').append(action.name());
        for (Param param : action.params()) {
            usage.append(param.isRequired() ? " <" + param.name() + ">" : " [" + param.name() + "]");
        }
        return usage.toString();
    }

    public static String describe(App app, Action action) {
        return usage(app, action) + (action.description().isBlank() ? "" : " - " + action.description());
    }

    private static Action findAction(App app, String name) {
        return app.actions().stream()
                .filter(action -> action.name().equalsIgnoreCase(name))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("App '" + app.id() + "' has no action '" + name
                        + "'. Type actions to see what you can run"));
    }

    private static Args bind(App app, Action action, List<String> values) {
        List<Param> params = action.params();
        if (values.size() > params.size()) {
            String hint = params.isEmpty() ? "" : ". Put text with spaces in quotes";
            throw new IllegalArgumentException("Too many arguments. Usage: " + usage(app, action) + hint);
        }

        Map<String, String> byName = new HashMap<>();
        for (int i = 0; i < values.size(); i++) {
            byName.put(params.get(i).name(), values.get(i));
        }

        Args args = new Args(byName);
        for (Param param : params) {
            if (param.isRequired() && args.get(param.name()).isEmpty()) {
                throw new IllegalArgumentException("Missing required argument '" + param.name()
                        + "'. Usage: " + usage(app, action));
            }
        }
        return args;
    }
}
