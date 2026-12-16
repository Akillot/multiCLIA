package tools.notify;

import core.Platform;
import core.ProcessText;

import java.io.IOException;
import java.time.Duration;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Notifier {

    static final String TITLE = "MultiCLIA";
    static final Duration MIN_DELAY = Duration.ofSeconds(10);
    static final Duration MAX_DELAY = Duration.ofHours(24);
    static final int MAX_TEXT = 200;
    private static final Pattern DELAY = Pattern.compile("(?:(\\d+)h)?(?:(\\d+)m)?(?:(\\d+)s)?");
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

    enum Desktop { MAC, WINDOWS, LINUX }

    interface Launcher {
        void start(List<String> command, Map<String, String> environment, boolean wait) throws IOException, InterruptedException;
    }

    private final Desktop desktop;
    private final Launcher launcher;
    private final Supplier<LocalTime> clock;

    Notifier(Desktop desktop, Launcher launcher, Supplier<LocalTime> clock) {
        this.desktop = desktop;
        this.launcher = launcher;
        this.clock = clock;
    }

    static Notifier system() {
        return new Notifier(current(), Notifier::launch, LocalTime::now);
    }

    static Desktop current() {
        if (Platform.isWindows()) return Desktop.WINDOWS;
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac") ? Desktop.MAC : Desktop.LINUX;
    }

    String send(String text) throws IOException, InterruptedException {
        String clean = clean(text);
        launcher.start(command(desktop, clean), environment(clean), desktop != Desktop.WINDOWS);
        return "Sent a notification: " + clean;
    }

    String remind(String delayText, String text) throws IOException, InterruptedException {
        Duration delay = parseDelay(delayText);
        String clean = clean(text);
        launcher.start(delayed(desktop, delay, command(desktop, clean)), environment(clean), false);
        return "Will remind you at " + clock.get().plus(delay).format(CLOCK) + ": " + clean
                + (desktop == Desktop.WINDOWS ? "" : " (keep this computer awake)");
    }

    static Duration parseDelay(String text) {
        String value = text.strip().toLowerCase(Locale.ROOT).replace(" ", "");
        if (value.matches("\\d+")) value += "m";
        Matcher matcher = DELAY.matcher(value);
        if (value.isEmpty() || !matcher.matches()) {
            throw new IllegalArgumentException("Delay must look like 20m, 1h30m, 90s or just minutes, got '" + text + "'");
        }
        Duration delay = Duration.ZERO;
        try {
            if (matcher.group(1) != null) delay = delay.plusHours(Long.parseLong(matcher.group(1)));
            if (matcher.group(2) != null) delay = delay.plusMinutes(Long.parseLong(matcher.group(2)));
            if (matcher.group(3) != null) delay = delay.plusSeconds(Long.parseLong(matcher.group(3)));
        } catch (NumberFormatException | ArithmeticException e) {
            throw new IllegalArgumentException("Delay is too long, the most is 24h");
        }
        if (delay.compareTo(MIN_DELAY) < 0 || delay.compareTo(MAX_DELAY) > 0) {
            throw new IllegalArgumentException("Delay must be from 10s to 24h, got '" + text + "'");
        }
        return delay;
    }

    static List<String> command(Desktop desktop, String text) {
        return switch (desktop) {
            case MAC -> List.of("osascript",
                    "-e", "on run argv",
                    "-e", "display notification (item 1 of argv) with title \"" + TITLE + "\"",
                    "-e", "end run", text);
            case LINUX -> List.of("notify-send", "--app-name=" + TITLE, "--", TITLE, text);
            case WINDOWS -> List.of("powershell", "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden", "-Command",
                    "Add-Type -AssemblyName System.Windows.Forms; Add-Type -AssemblyName System.Drawing; "
                            + "$n = New-Object System.Windows.Forms.NotifyIcon; "
                            + "$n.Icon = [System.Drawing.SystemIcons]::Information; $n.Visible = $true; "
                            + "$n.ShowBalloonTip(8000, '" + TITLE + "', $env:MULTICLIA_TEXT, 'Info'); "
                            + "Start-Sleep -Seconds 9; $n.Dispose()");
        };
    }

    static List<String> delayed(Desktop desktop, Duration delay, List<String> command) {
        List<String> result = new ArrayList<>();
        if (desktop == Desktop.WINDOWS) {
            result.addAll(command.subList(0, command.size() - 1));
            result.add("Start-Sleep -Seconds " + delay.toSeconds() + "; " + command.get(command.size() - 1));
            return result;
        }
        result.addAll(List.of("nohup", "sh", "-c", "sleep \"$1\"; shift; exec \"$@\"", "sh", String.valueOf(delay.toSeconds())));
        result.addAll(command);
        return result;
    }

    private static Map<String, String> environment(String text) {
        return Map.of("MULTICLIA_TEXT", text);
    }

    private static String clean(String text) {
        String single = text.strip().replaceAll("\\s+", " ").replaceAll("\\p{Cntrl}", "");
        if (single.isEmpty()) throw new IllegalArgumentException("The notification text is empty");
        return single.length() > MAX_TEXT ? single.substring(0, MAX_TEXT - 1) + "…" : single;
    }

    private static void launch(List<String> command, Map<String, String> environment, boolean wait)
            throws IOException, InterruptedException {
        if (wait) {
            ProcessText.Captured result = ProcessText.capture(command, null, environment, Duration.ofSeconds(10));
            if (result.exitCode() != 0) {
                throw new IOException("Could not show a notification: "
                        + (result.errors().isEmpty() ? "exit code " + result.exitCode() : result.errors().lines().findFirst().orElse("")));
            }
            return;
        }
        ProcessBuilder builder = new ProcessBuilder(command)
                .redirectInput(ProcessBuilder.Redirect.from(new java.io.File(Platform.isWindows() ? "NUL" : "/dev/null")))
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD);
        builder.environment().putAll(environment);
        try {
            builder.start();
        } catch (IOException e) {
            throw new IOException("Cannot start '" + command.get(0) + "'"
                    + (command.contains("notify-send") ? ". Install libnotify (notify-send)" : ""), e);
        }
    }
}
