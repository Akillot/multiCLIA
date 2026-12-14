package core.app;

import java.util.List;
import java.util.Objects;

public record Action(String name, String description, List<Param> params, Handler handler) {

    @FunctionalInterface
    public interface Handler {
        String run(Args args) throws Exception;
    }

    public Action {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Action name must not be blank or null, got '" + name + "'");
        Objects.requireNonNull(handler, "Action '" + name + "' must have a handler");
        params = List.copyOf(params);
    }

    public String run(Args args) throws Exception {
        return handler.run(args);
    }
}
