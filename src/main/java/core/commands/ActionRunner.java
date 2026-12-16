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
        InputSplitter.Head head = InputSplitter.splitFirst(line.strip(), 1);
        App app = appOf(head.words().get(0));
        Action action = actionOf(app, head.words().get(0));

        List<String> values;
        if (endsWithRest(action)) {
            InputSplitter.Head before = InputSplitter.splitFirst(head.rest(), action.params().size() - 1);
            values = new ArrayList<>(before.words());
            if (!before.rest().isEmpty()) values.add(before.rest());
        } else {
            values = InputSplitter.split(head.rest());
        }
        return action.run(bind(app, action, values));
    }

    public String run(List<String> words) throws Exception {
        App app = appOf(words.get(0));
        Action action = actionOf(app, words.get(0));

        List<String> values = new ArrayList<>(words.subList(1, words.size()));
        int restAt = action.params().size() - 1;
        if (endsWithRest(action) && values.size() > restAt + 1) {
            List<String> tail = values.subList(restAt, values.size());
            String rest = InputSplitter.join(tail);
            tail.clear();
            values.add(rest);
        }
        return action.run(bind(app, action, values));
    }

    public Action.Output outputOf(String line) {
        String call = InputSplitter.splitFirst(line.strip(), 1).words().get(0);
        return actionOf(appOf(call), call).output();
    }

    private App appOf(String call) {
        String id = call.split("\\.", 2)[0];
        return registry.find(id).orElseThrow(() ->
                new IllegalArgumentException("Unknown app '" + id + "'. Type help to see what you can run"));
    }

    private static Action actionOf(App app, String call) {
        String[] path = call.split("\\.", 2);
        if (path.length < 2) throw new IllegalArgumentException("Use app.action, e.g. time.now");
        return findAction(app, path[1]);
    }

    private static boolean endsWithRest(Action action) {
        List<Param> params = action.params();
        return !params.isEmpty() && params.get(params.size() - 1).isRest();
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

    private static Action findAction(App app, String name) {
        return app.actions().stream()
                .filter(action -> action.name().equalsIgnoreCase(name))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("App '" + app.id() + "' has no command '" + name
                        + "'. Type help to see what you can run"));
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
