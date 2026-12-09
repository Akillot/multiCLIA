package core.app;

import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

public record Args(Map<String, String> values) {

    public Args {
        values = Map.copyOf(values);
    }

    public Optional<String> get(String name) {
        return Optional.ofNullable(values.get(name)).filter(Predicate.not(String::isBlank));
    }

    public String require(String name) {
        return get(name).orElseThrow(() -> new IllegalArgumentException("Missing required argument '" + name + "'"));
    }
}
