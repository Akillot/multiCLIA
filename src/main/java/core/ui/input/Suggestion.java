package core.ui.input;

public record Suggestion(String text, String description, boolean takesArguments) {

    public static Suggestion command(String text) {
        return new Suggestion(text, "", false);
    }
}
