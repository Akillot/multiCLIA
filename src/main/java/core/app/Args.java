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

    public int requireInt(String name) {
        String value = require(name).trim();
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Argument '" + name + "' must be a whole number, got '" + value + "'", e);
        }
    }
}
