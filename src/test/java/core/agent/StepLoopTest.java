package core.agent;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StepLoopTest {

    private static final ActionCatalog CATALOG = PlanTest.CATALOG;

    private static Chat scripted(List<String> userMessages, String... replies) {
        Deque<String> queue = new ArrayDeque<>(List.of(replies));
        return (messages, schema) -> {
            userMessages.add(messages.get(messages.size() - 1).content());
            return queue.isEmpty() ? "{\"action\":\"done\",\"args\":[\"ok\"]}" : queue.removeFirst();
        };
    }

    @Test
    void feedsResultsAndErrorsBackUntilDone() throws Exception {
        List<String> seen = new ArrayList<>();
        Chat chat = scripted(seen,
                "{\"action\":\"network.ip\",\"args\":[\"\"]}",
                "{\"action\":\"weather.city\",\"args\":[]}",
                "not json",
                "{\"action\":\"weather.city\",\"args\":[\"Prague /no_think\"]}",
                "{\"action\":\"done\",\"args\":[\"Prague is +3\"]}");
        List<String> executed = new ArrayList<>();

        StepLoop.Outcome outcome = new StepLoop(chat, CATALOG, (action, args) -> {
            executed.add(action + " " + args);
            return action.equals("network.ip") ? "Location: Prague" : "+3 °C";
        }, (a, b) -> true, (a, b) -> { }).run("weather where I am");

        assertTrue(outcome.finished());
        assertEquals("Prague is +3", outcome.summary());
        assertEquals(List.of("network.ip []", "weather.city [Prague]"), executed);
        assertEquals(5, outcome.modelCalls());
        assertEquals("Result of network.ip:\nLocation: Prague", seen.get(1));
        assertTrue(seen.get(2).startsWith("Error: weather.city takes 1 argument"), seen.get(2));
        assertTrue(seen.get(3).startsWith("Error: your reply was not JSON"), seen.get(3));
    }

    @Test
    void failedActionsGoBackToTheModel() throws Exception {
        List<String> seen = new ArrayList<>();
        Chat chat = scripted(seen,
                "{\"action\":\"weather.city\",\"args\":[\"Atlantis\"]}",
                "{\"action\":\"weather.city\",\"args\":[\"Kyiv\"]}");

        StepLoop.Outcome outcome = new StepLoop(chat, CATALOG, (action, args) -> {
            if (args.get(0).equals("Atlantis")) throw new IllegalArgumentException("No such city");
            return "-4 °C";
        }, (a, b) -> true, (a, b) -> { }).run("x");

        assertTrue(outcome.finished());
        assertTrue(seen.get(1).startsWith("Error: weather.city failed: No such city. Fix the arguments if you can"), seen.get(1));
        assertEquals(List.of("weather.city"), outcome.succeeded().stream().map(StepLoop.Step::action).toList());
        assertEquals(2, outcome.steps().size());
    }

    @Test
    void stopsWhenAChangeIsNotAllowed() throws Exception {
        Chat chat = scripted(new ArrayList<>(), "{\"action\":\"notes.add\",\"args\":[\"hi\"]}");
        List<String> executed = new ArrayList<>();

        StepLoop.Outcome outcome = new StepLoop(chat, CATALOG, (action, args) -> {
            executed.add(action);
            return "";
        }, (action, args) -> false, (a, b) -> { }).run("x");

        assertFalse(outcome.finished());
        assertEquals("notes.add changes things and was not allowed", outcome.note());
        assertEquals(List.of(), executed);
    }

    @Test
    void stopsOnTheSameErrorThreeTimes() throws Exception {
        Chat chat = (messages, schema) -> "{\"action\":\"network.ip\",\"args\":[\"x\"]}";

        StepLoop.Outcome outcome = new StepLoop(chat, CATALOG, (a, b) -> "", (a, b) -> true, (a, b) -> { }).run("x");

        assertFalse(outcome.finished());
        assertEquals(3, outcome.modelCalls());
        assertEquals("stopped, the model kept repeating calls that could not help", outcome.note());
    }

    @Test
    void oldResultsShrinkSoTheConversationFitsTheModel() {
        List<Chat.Message> messages = new ArrayList<>(List.of(Chat.Message.system("rules"), Chat.Message.user("Result of the user goal " + "g".repeat(5_000))));
        for (int i = 0; i < 7; i++) {
            messages.add(Chat.Message.assistant("{}"));
            messages.add(Chat.Message.user(StepLoop.RESULT + "web.read:\n" + String.valueOf((char) ('a' + i)).repeat(4_000)));
        }

        StepLoop.makeRoom(messages);

        int total = messages.stream().skip(2).filter(m -> m.content().startsWith(StepLoop.RESULT)).mapToInt(m -> m.content().length()).sum();
        assertTrue(total <= StepLoop.MAX_RESULTS_LENGTH - StepLoop.MAX_RESULT_LENGTH, "total " + total);
        assertTrue(messages.get(3).content().endsWith("… (cut to make room, it had 4020 characters)"), messages.get(3).content());
        assertEquals(StepLoop.RESULT + "web.read:\n" + "g".repeat(4_000), messages.get(15).content());
        assertEquals(5_000 + 24, messages.get(1).content().length());
    }

    @Test
    void doesNotRunFailedOrFinishedCallsAgain() throws Exception {
        List<String> seen = new ArrayList<>();
        Chat chat = (messages, schema) -> {
            seen.add(messages.get(messages.size() - 1).content());
            String city = messages.size() % 4 == 2 ? "Qwzxville" : "Kyiv";
            return "{\"action\":\"weather.city\",\"args\":[\"" + city + "\"]}";
        };
        List<String> executed = new ArrayList<>();

        StepLoop.Outcome outcome = new StepLoop(chat, CATALOG, (action, args) -> {
            executed.add(args.get(0));
            if (args.get(0).equals("Qwzxville")) throw new IllegalArgumentException("City 'Qwzxville' was not found");
            return "Kyiv: -1 °C";
        }, (a, b) -> true, (a, b) -> { }).run("weather in Qwzxville and Kyiv");

        assertEquals(List.of("Qwzxville", "Kyiv"), executed);
        assertFalse(outcome.finished());
        assertEquals(5, outcome.modelCalls());
        assertTrue(seen.get(3).startsWith("Error: weather.city with these arguments already failed: City 'Qwzxville' was not found."), seen.get(3));
        assertTrue(seen.get(4).startsWith("You already ran weather.city with these arguments"), seen.get(4));
    }

    @Test
    void stopsAfterTheCallLimitAndCutsLongResults() throws Exception {
        List<String> seen = new ArrayList<>();
        Chat chat = (messages, schema) -> {
            seen.add(messages.get(messages.size() - 1).content());
            return "{\"action\":\"weather.city\",\"args\":[\"city" + messages.size() + "\"]}";
        };

        StepLoop.Outcome outcome = new StepLoop(chat, CATALOG, (a, b) -> "x".repeat(StepLoop.MAX_RESULT_LENGTH + 10),
                (a, b) -> true, (a, b) -> { }).run("x");

        assertEquals("stopped after 12 model calls", outcome.note());
        assertTrue(seen.get(1).endsWith("(cut, " + (StepLoop.MAX_RESULT_LENGTH + 10) + " characters in all)"));
        assertTrue(new StepLoop(chat, CATALOG, null, null, null).schema().toString().contains("\"done\""));
    }

    private static DoTask.Console console(boolean interactive, List<String> shown, String... answers) {
        Deque<String> queue = new ArrayDeque<>(List.of(answers));
        return new DoTask.Console() {
            @Override public boolean interactive() { return interactive; }
            @Override public void show(String text) { shown.add(text); }
            @Override public Optional<String> ask(String prompt) {
                shown.add(prompt);
                return Optional.ofNullable(queue.poll());
            }
        };
    }

    @Test
    void doTaskShowsStepsAsksForChangesAndReports() throws Exception {
        List<String> shown = new ArrayList<>();
        Chat chat = scripted(new ArrayList<>(),
                "{\"action\":\"weather.city\",\"args\":[\"Kyiv\"]}",
                "{\"action\":\"notes.add\",\"args\":[\"Kyiv: -4 °C\"]}",
                "{\"action\":\"done\",\"args\":[\"Saved the weather\"]}");

        String report = new DoTask(chat, CATALOG, (action, args) -> action.equals("weather.city") ? "Kyiv: -4 °C" : "Saved note 1",
                console(true, shown, "y")).run("note the weather");

        assertEquals(List.of("  1. weather.city Kyiv",
                "  2. notes.add \"Kyiv: -4 °C\"  ⚠ changes things. Run it? [y/N] "), shown);
        assertEquals("Saved the weather\n\n1. weather.city Kyiv\n   Kyiv: -4 °C\n2. notes.add \"Kyiv: -4 °C\"\n   Saved note 1", report);
    }

    @Test
    void reportKeepsWholeLinesSoQrCodesStayIntact() {
        String qr = ("█▀▀▀▀▀▀▀█ ▄▀▄ █▀▀▀▀▀▀▀█\n").repeat(30).strip();
        String page = "line\n".repeat(45).strip();
        StepLoop.Outcome outcome = new StepLoop.Outcome(List.of(
                new StepLoop.Step("qr.make", List.of("x"), qr, true),
                new StepLoop.Step("web.read", List.of("y"), page, true)), "ok", true, "", 3);

        String steps = DoTask.report(outcome, true).steps();

        assertTrue(steps.contains(qr.replace("\n", "\n   ")), steps);
        assertTrue(steps.endsWith("   line\n   … 5 more lines"), steps);
    }

    @Test
    void doTaskWithoutATerminalDoesNotChangeThings() throws Exception {
        Chat chat = scripted(new ArrayList<>(), "{\"action\":\"notes.add\",\"args\":[\"x\"]}");

        String report = new DoTask(chat, CATALOG, (a, b) -> "", console(false, new ArrayList<>())).run("x");

        assertEquals("Not finished: notes.add changes things and was not allowed\n"
                + "Steps that change things run only after you confirm them, so start ai.do in a terminal", report);
    }
}
