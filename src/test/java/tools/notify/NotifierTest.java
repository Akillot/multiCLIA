package tools.notify;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NotifierTest {

    record Started(List<String> command, Map<String, String> environment, boolean waited) {}

    private final List<Started> started = new ArrayList<>();

    private Notifier notifier(Notifier.Desktop desktop) {
        return new Notifier(desktop, (command, environment, wait) -> started.add(new Started(command, environment, wait)),
                () -> LocalTime.of(14, 5));
    }

    @Test
    void delaysInDifferentForms() {
        assertEquals(Duration.ofMinutes(20), Notifier.parseDelay("20"));
        assertEquals(Duration.ofMinutes(20), Notifier.parseDelay("20m"));
        assertEquals(Duration.ofMinutes(90), Notifier.parseDelay("1h30m"));
        assertEquals(Duration.ofSeconds(90), Notifier.parseDelay("90S"));
        assertEquals(Duration.ofHours(24), Notifier.parseDelay("24h"));
    }

    @Test
    void badDelaysAreExplained() {
        assertThrows(IllegalArgumentException.class, () -> Notifier.parseDelay("5s"));
        assertThrows(IllegalArgumentException.class, () -> Notifier.parseDelay("25h"));
        assertThrows(IllegalArgumentException.class, () -> Notifier.parseDelay("2d"));
        assertThrows(IllegalArgumentException.class, () -> Notifier.parseDelay(""));
        assertThrows(IllegalArgumentException.class, () -> Notifier.parseDelay("h"));
        assertThrows(IllegalArgumentException.class, () -> Notifier.parseDelay("99999999999999999999h"));
    }

    @Test
    void macNotificationPassesTheTextAsAnArgument() throws Exception {
        String answer = notifier(Notifier.Desktop.MAC).send("say \"hi\" & bye");

        assertEquals("Sent a notification: say \"hi\" & bye", answer);
        Started call = started.get(0);
        assertEquals("osascript", call.command().get(0));
        assertEquals("say \"hi\" & bye", call.command().get(call.command().size() - 1));
        assertTrue(call.waited());
    }

    @Test
    void windowsReadsTheTextFromTheEnvironment() throws Exception {
        notifier(Notifier.Desktop.WINDOWS).send("hello");

        Started call = started.get(0);
        assertEquals("hello", call.environment().get("MULTICLIA_TEXT"));
        assertTrue(call.command().stream().noneMatch(word -> word.contains("hello")));
        assertTrue(!call.waited());
    }

    @Test
    void reminderSleepsInTheBackground() throws Exception {
        String answer = notifier(Notifier.Desktop.LINUX).remind("20m", "stretch\nnow");

        assertEquals("Will remind you at 14:25: stretch now (keep this computer awake)", answer);
        Started call = started.get(0);
        assertEquals(List.of("nohup", "sh", "-c", "sleep \"$1\"; shift; exec \"$@\"", "sh", "1200",
                "notify-send", "--app-name=MultiCLIA", "--", "MultiCLIA", "stretch now"), call.command());
        assertTrue(!call.waited());
    }

    @Test
    void windowsReminderSleepsInsidePowershell() {
        List<String> command = Notifier.delayed(Notifier.Desktop.WINDOWS, Duration.ofSeconds(30),
                Notifier.command(Notifier.Desktop.WINDOWS, "x"));

        assertTrue(command.get(command.size() - 1).startsWith("Start-Sleep -Seconds 30; Add-Type"), command.toString());
    }

    @Test
    void longOrEmptyTexts() throws Exception {
        notifier(Notifier.Desktop.MAC).send("a".repeat(300));
        List<String> command = started.get(0).command();

        assertEquals(Notifier.MAX_TEXT, command.get(command.size() - 1).length());
        assertThrows(IllegalArgumentException.class, () -> notifier(Notifier.Desktop.MAC).send(" \n "));
    }
}
