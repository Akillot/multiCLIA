package tools.clipboard;

import core.Platform;
import core.ProcessText;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;

final class Clipboard {

    static final int MAX_TEXT = 20_000;
    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    private static final Map<String, String> UTF8 = Map.of("LANG", "en_US.UTF-8", "LC_ALL", "en_US.UTF-8");

    enum System { MAC, WINDOWS, WAYLAND, X11 }

    private Clipboard() {}

    static System current() {
        String os = java.lang.System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
        if (Platform.isWindows()) return System.WINDOWS;
        if (os.contains("mac")) return System.MAC;
        return java.lang.System.getenv("WAYLAND_DISPLAY") != null ? System.WAYLAND : System.X11;
    }

    static List<String> copyCommand(System system) {
        return switch (system) {
            case MAC -> List.of("pbcopy");
            case WINDOWS -> List.of("powershell", "-NoProfile", "-NonInteractive", "-Command",
                    "Set-Clipboard -Value ([Text.Encoding]::UTF8.GetString([Convert]::FromBase64String([Console]::In.ReadToEnd().Trim())))");
            case WAYLAND -> List.of("wl-copy");
            case X11 -> List.of("xclip", "-selection", "clipboard", "-in");
        };
    }

    static List<String> pasteCommand(System system) {
        return switch (system) {
            case MAC -> List.of("pbpaste");
            case WINDOWS -> List.of("powershell", "-NoProfile", "-NonInteractive", "-Command",
                    "$t = Get-Clipboard -Raw; if ($t) { [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($t)) }");
            case WAYLAND -> List.of("wl-paste", "--no-newline");
            case X11 -> List.of("xclip", "-selection", "clipboard", "-out");
        };
    }

    static String copy(String text) throws IOException, InterruptedException {
        System system = current();
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        byte[] input = system == System.WINDOWS ? Base64.getEncoder().encode(bytes) : bytes;
        ProcessText.Captured result = run(copyCommand(system), input);
        if (result.exitCode() != 0) throw new IOException("Could not copy: " + describe(result));
        return "Copied " + text.length() + (text.length() == 1 ? " character" : " characters") + " to the clipboard";
    }

    static String paste() throws IOException, InterruptedException {
        System system = current();
        ProcessText.Captured result = run(pasteCommand(system), null);
        String text = decode(system, result.output());
        if (text.isEmpty()) return "The clipboard is empty or holds no text";
        if (result.exitCode() != 0) throw new IOException("Could not read the clipboard: " + describe(result));
        return text.length() > MAX_TEXT ? text.substring(0, MAX_TEXT) + "\n… (cut, " + text.length() + " characters in all)" : text;
    }

    static String decode(System system, byte[] output) {
        if (system != System.WINDOWS) return new String(output, StandardCharsets.UTF_8);
        String base64 = new String(output, StandardCharsets.US_ASCII).strip();
        if (base64.isEmpty()) return "";
        return new String(Base64.getDecoder().decode(base64), StandardCharsets.UTF_8);
    }

    private static ProcessText.Captured run(List<String> command, byte[] input) throws IOException, InterruptedException {
        try {
            return ProcessText.capture(command, input, UTF8, TIMEOUT);
        } catch (IOException e) {
            if (!e.getMessage().startsWith("Cannot start")) throw e;
            String hint = switch (current()) {
                case WAYLAND -> ". Install wl-clipboard";
                case X11 -> ". Install xclip";
                default -> "";
            };
            throw new IOException("Cannot reach the clipboard: '" + command.get(0) + "' is missing" + hint);
        }
    }

    private static String describe(ProcessText.Captured result) {
        return result.errors().isEmpty() ? "exit code " + result.exitCode() : result.errors().lines().findFirst().orElse("");
    }
}
