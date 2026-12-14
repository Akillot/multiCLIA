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

    private static final Pattern ACTION_CALL = Pattern.compile("[^\\s.\"]+\\.[^\\s.\"]+(\\s.*)?");

    private final AppRegistry registry;

    public ActionRunner(AppRegistry registry) {
        this.registry = registry;
    }

    public static boolean isActionCall(String line) {
        return ACTION_CALL.matcher(line.trim()).matches();
    }

    public String run(String line) throws Exception {
        List<String> parts = InputSplitter.split(line);
        String[] path = parts.get(0).split("\\.", 2);

        App app = registry.find(path[0]).orElseThrow(() ->
                new IllegalArgumentException("Unknown app '" + path[0] + "'. Type actions to see what you can run"));
        Action action = findAction(app, path[1]);

        return action.run(bind(app, action, parts.subList(1, parts.size())));
    }

    public static String usage(App app, Action action) {
        StringBuilder usage = new StringBuilder(app.id()).append('.').append(action.name());
        for (Param param : action.params()) {
            usage.append(param.isRequired() ? " <" + param.name() + ">" : " [" + param.name() + "]");
        }
        return usage.toString();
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
