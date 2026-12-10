package core.app;

public record Param(String name, String description, boolean isRequired) {

    public Param {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Param name must not be blank or null, got '" + name + "'");
    }

    public static Param required(String name, String description) {
        return new Param(name, description, true);
    }

    public static Param optional(String name, String description) {
        return new Param(name, description, false);
    }
}
