package core.commands;

import core.app.Action;
import core.app.App;
import core.app.AppRegistry;
import core.app.Args;
import core.app.Command;
import core.app.Param;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

public final class ActionRunner {

    private static final Pattern ACTION_CALL = Pattern.compile("[^\\s.\"]+\\.[^\\s.\"][^\\s\"]*(\\s.*)?");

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
                new IllegalArgumentException("Unknown app '" + path[0] + "'. Type help to see what you can run"));
        Action action = findAction(app, path[1]);

        return action.run(bind(app, action, parts.subList(1, parts.size())));
    }

    public static String usage(App app, Action action) {
        return app.id() + "." + signature(action);
    }

    public static String signature(Action action) {
        return signature(action, false);
    }

    public static String signature(Action action, boolean allOptional) {
        StringBuilder signature = new StringBuilder(action.name());
        for (Param param : action.params()) {
            boolean required = param.isRequired() && !allOptional;
            String name = param.name() + (param.isRest() ? "..." : "");
            signature.append(required ? " <" + name + ">" : " [" + name + "]");
        }
        return signature.toString();
    }

    public Optional<Command> command(String line) {
        List<String> parts = InputSplitter.split(line);
        if (parts.size() != 1) return Optional.empty();
        String[] path = parts.get(0).split("\\.", 2);
        if (path.length < 2) return Optional.empty();
        return registry.find(path[0]).flatMap(app -> app.commands().stream()
                .filter(command -> command.name().equalsIgnoreCase(path[1]))
                .findFirst());
    }

    private static List<String> joinRest(List<Param> params, List<String> words) {
        boolean endsWithRest = !params.isEmpty() && params.get(params.size() - 1).isRest();
        if (!endsWithRest || words.size() <= params.size()) return words;

        List<String> values = new ArrayList<>(words.subList(0, params.size() - 1));
        values.add(InputSplitter.join(words.subList(params.size() - 1, words.size())));
        return values;
    }

    private static Action findAction(App app, String name) {
        return app.actions().stream()
                .filter(action -> action.name().equalsIgnoreCase(name))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("App '" + app.id() + "' has no command '" + name
                        + "'. Type help to see what you can run"));
    }

    private static Args bind(App app, Action action, List<String> words) {
        List<Param> params = action.params();
        List<String> values = joinRest(params, words);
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
