package eval;

import core.agent.ActionCatalog;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EvalTasksTest {

    private final ActionCatalog catalog = ActionCatalog.of(core.commands.CommandHandler.createRegistry());

    @Test
    void thirtyTasksWithUniqueIdsTenOfThemHard() {
        Set<String> ids = new HashSet<>();
        EvalTasks.ALL.forEach(task -> assertTrue(ids.add(task.id()), task.id()));
        assertEquals(30, ids.size());
        assertEquals(10, ids.stream().filter(id -> id.startsWith("hard-")).count());
    }

    @Test
    void optionalStepsMayBeSkipped() {
        EvalTask task = EvalTasks.ALL.stream().filter(t -> t.id().equals("hard-ru-if-big-file")).findFirst().orElseThrow();
        EvalTask.Call largest = new EvalTask.Call("files.largest", List.of("~/Downloads"));
        EvalTask.Call note = new EvalTask.Call("notes.add", List.of("удалить movie.mkv"));

        assertNull(task.mismatch(List.of(largest, note)));
        assertNull(task.mismatch(List.of(largest, new EvalTask.Call("calc.convert", List.of("4300", "MB", "GB")), note)));
        assertEquals("step 2: notify.send instead of notes.add", task.mismatch(List.of(largest, new EvalTask.Call("notify.send", List.of("ok")))));
    }

    @Test
    void expectedStepsUseRealActionsWithFittingArguments() {
        for (EvalTask task : EvalTasks.ALL) {
            for (EvalTask.Step step : task.expected()) {
                ActionCatalog.Entry entry = catalog.find(step.action()).orElseThrow(() -> new AssertionError(task.id() + ": " + step.action()));
                long required = step.args().stream().filter(arg -> !arg.optional()).count();
                assertTrue(required >= entry.required() && step.args().size() <= entry.params().size(),
                        task.id() + ": " + step.action() + " vs " + entry.usage());
            }
            task.stubs().keySet().forEach(name -> assertTrue(catalog.find(name).isPresent(), task.id() + " stub " + name));
        }
    }

    @Test
    void catalogKeepsOnlyActionsForTheModel() {
        List<String> names = catalog.names();

        assertTrue(names.containsAll(List.of("network.ip", "files.write", "calc.convert", "settings.memory")), names.toString());
        assertTrue(names.stream().noneMatch(name -> name.startsWith("ai.") || name.startsWith("apps.")), names.toString());
        assertTrue(names.stream().noneMatch(name -> name.equals("settings.colors")), names.toString());
        assertEquals("files.write takes 2 arguments: files.write <file> <text...>, got 1", catalog.checkArgs("files.write", List.of("a")));
        assertNull(catalog.checkArgs("time.now", List.of()));
    }

    @Test
    void mismatchExplainsTheFirstDifference() {
        EvalTask task = EvalTasks.ALL.get(0);

        assertNull(task.mismatch(List.of(new EvalTask.Call("network.ip", List.of()),
                new EvalTask.Call("weather.city", List.of("Prague")),
                new EvalTask.Call("qr.make", List.of("Prague: +3 °C")))));
        assertEquals("2 actions instead of 3", task.mismatch(List.of(new EvalTask.Call("network.ip", List.of()),
                new EvalTask.Call("weather.city", List.of("Prague")))));
        assertEquals("step 2 argument 1: 'Kyiv', expected contains Prague", task.mismatch(List.of(new EvalTask.Call("network.ip", List.of()),
                new EvalTask.Call("weather.city", List.of("Kyiv")), new EvalTask.Call("qr.make", List.of("3")))));
    }
}
