package core.app;

import java.util.List;
import java.util.Objects;

public record Action(String name, String description, List<Param> params, Handler handler, Output output,
                     boolean changes) {

    public enum Output { TEXT, MARKDOWN }

    @FunctionalInterface
    public interface Handler {
        String run(Args args) throws Exception;
    }

    public Action {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Action name must not be blank or null, got '" + name + "'");
        Objects.requireNonNull(handler, "Action '" + name + "' must have a handler");
        params = List.copyOf(params);
        Objects.requireNonNull(output, "Action '" + name + "' must have an output kind");
        for (int i = 0; i < params.size() - 1; i++) {
            if (params.get(i).isRest()) {
                throw new IllegalArgumentException("Action '" + name + "': only the last param can take the rest of the line");
            }
        }
    }

    public Action(String name, String description, List<Param> params, Handler handler) {
        this(name, description, params, handler, Output.TEXT, false);
    }

    public Action(String name, String description, List<Param> params, Handler handler, Output output) {
        this(name, description, params, handler, output, false);
    }

    public Action changing() {
        return new Action(name, description, params, handler, output, true);
    }

    public String run(Args args) throws Exception {
        return handler.run(args);
    }
}
