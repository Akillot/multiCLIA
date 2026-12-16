package core.app;

public record Param(String name, String description, boolean isRequired, boolean isRest) {

    public Param {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Param name must not be blank or null, got '" + name + "'");
    }

    public Param(String name, String description, boolean isRequired) {
        this(name, description, isRequired, false);
    }

    public static Param required(String name, String description) {
        return new Param(name, description, true);
    }

    public static Param optional(String name, String description) {
        return new Param(name, description, false);
    }

    public static Param rest(String name, String description) {
        return new Param(name, description, true, true);
    }
}
