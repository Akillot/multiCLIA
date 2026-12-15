package core.app;

import java.util.Objects;
import java.util.function.BooleanSupplier;

public record Command(String name, String description, BooleanSupplier step) {

    public Command {
        if (name == null || name.isBlank() || name.contains(".") || name.chars().anyMatch(Character::isWhitespace)) {
            throw new IllegalArgumentException("Command name must be one word without dots, got '" + name + "'");
        }
        Objects.requireNonNull(description, "Command '" + name + "' must have a description");
        Objects.requireNonNull(step, "Command '" + name + "' must have a step");
    }

    public static Command of(String name, String description, Runnable step) {
        Objects.requireNonNull(step, "Command '" + name + "' must have a step");
        return new Command(name, description, () -> {
            step.run();
            return false;
        });
    }

    public boolean run() {
        return step.getAsBoolean();
    }
}
