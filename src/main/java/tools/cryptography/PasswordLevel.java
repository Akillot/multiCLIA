package tools.cryptography;

import java.util.Locale;
import java.util.Optional;

public enum PasswordLevel {
    LIGHT("1", "abcdefghijklmnopqrstuvwxyz"),
    MEDIUM("2", "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"),
    STRONG("3", "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789!@#$%^&*()_+"),
    EXTRA("4", "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789<>.,/|\\?!+-*&^%$#@~'}{)(");

    private final String number;
    private final String charPool;

    PasswordLevel(String number, String charPool) {
        this.number = number;
        this.charPool = charPool;
    }

    public String charPool() {
        return charPool;
    }

    public static Optional<PasswordLevel> parse(String input) {
        if (input == null) return Optional.empty();
        String value = input.trim().toLowerCase(Locale.ROOT);
        for (PasswordLevel level : values()) {
            if (level.name().toLowerCase(Locale.ROOT).equals(value) || level.number.equals(value)) {
                return Optional.of(level);
            }
        }
        return Optional.empty();
    }

    public static PasswordLevel require(String input) {
        return parse(input).orElseThrow(() -> new IllegalArgumentException(
                "Unknown password level '" + input + "'. Use light, medium, strong or extra"));
    }
}
