package core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class Platform {

    private static final boolean WINDOWS = isWindows(System.getProperty("os.name", ""));

    private Platform() {}

    public static boolean isWindows() {
        return WINDOWS;
    }

    static boolean isWindows(String osName) {
        return osName.toLowerCase(Locale.ROOT).startsWith("windows");
    }

    public static List<String> ping(String host) {
        return ping(host, WINDOWS);
    }

    static List<String> ping(String host, boolean windows) {
        return List.of("ping", windows ? "-n" : "-c", "4", host);
    }

    public static List<String> traceRoute(String host) {
        return traceRoute(host, WINDOWS);
    }

    static List<String> traceRoute(String host, boolean windows) {
        return List.of(windows ? "tracert" : "traceroute", host);
    }

    public static List<String> shell(List<String> words) {
        return shell(words, WINDOWS);
    }

    static List<String> shell(List<String> words, boolean windows) {
        if (!windows) return List.copyOf(words);
        List<String> command = new ArrayList<>(List.of("cmd", "/c"));
        command.addAll(words);
        return command;
    }

    public static List<String> launch(List<String> command) {
        return launch(command, WINDOWS);
    }

    static List<String> launch(List<String> command, boolean windows) {
        String program = command.get(0);
        boolean bare = !program.contains("/") && !program.contains("\\") && !program.contains(".");
        return windows && bare ? shell(command, true) : List.copyOf(command);
    }
}
