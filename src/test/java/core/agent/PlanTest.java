package core.agent;

import core.app.Action;
import core.app.App;
import core.app.AppRegistry;
import core.app.Param;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlanTest {

    private static App app(String id, Action... actions) {
        return new App() {
            @Override public String id() { return id; }
            @Override public String name() { return id; }
            @Override public String description() { return id; }
            @Override public List<Action> actions() { return List.of(actions); }
            @Override public void run() { }
        };
    }

    static final ActionCatalog CATALOG = catalog();

    private static ActionCatalog catalog() {
        AppRegistry registry = new AppRegistry();
        registry.register(app("network", new Action("ip", "IP", List.of(), args -> "")));
        registry.register(app("weather", new Action("city", "Weather", List.of(Param.required("city", "City")), args -> "")));
        registry.register(app("notes", new Action("add", "Add", List.of(Param.rest("text", "Text")), args -> "").changing()));
        registry.register(app("notify", new Action("send", "Send", List.of(Param.rest("text", "Text")), args -> "")));
        registry.register(app("ai", new Action("ask", "Ask", List.of(Param.rest("prompt", "Prompt")), args -> "")));
        return ActionCatalog.of(registry);
    }

    private static Plan plan(String json) {
        return PlanFormat.parse(json);
    }

    @Test
    void catalogLeavesOutAiAndMarksChanges() {
        assertEquals(List.of("network.ip", "weather.city", "notes.add", "notify.send"), CATALOG.names());
        assertTrue(CATALOG.find("notes.add").orElseThrow().line().endsWith("[changes things]"));
        assertEquals("network.ip takes no arguments: network.ip, got 1", CATALOG.checkArgs("network.ip", List.of("x")));
    }

    @Test
    void parseCleansThinkSwitchesAndEmptyTails() {
        Plan plan = plan("""
                {"steps":[{"action":"network.ip","args":[""],"as":"$ip"},
                {"action":"notes.add","args":["pass sunflower42 /no_think"],"as":"n","when":""}]}""");

        assertEquals(List.of(), plan.steps().get(0).args());
        assertEquals("ip", plan.steps().get(0).as());
        assertEquals(List.of("pass sunflower42"), plan.steps().get(1).args());
        assertEquals(null, plan.steps().get(1).when());
        assertThrows(IllegalArgumentException.class, () -> plan("not json"));
        assertThrows(IllegalArgumentException.class, () -> plan("{\"plan\":[]}"));
    }

    @Test
    void validPlanHasNoProblems() {
        Plan plan = plan("""
                {"steps":[{"action":"network.ip","args":[],"as":"ip"},
                {"action":"ask","args":["Which city?","$ip"],"as":"city"},
                {"action":"weather.city","args":["$city"],"as":"w"},
                {"action":"notes.add","args":["Weather in $city: $w, cost $$5"],"as":"n","when":"$city != Kyiv"}]}""");

        assertEquals(List.of(), PlanValidator.problems(plan, CATALOG));
    }

    @Test
    void validatorExplainsEveryKindOfMistake() {
        Plan plan = plan("""
                {"steps":[{"action":"network.ip","args":["x"],"as":"ip"},
                {"action":"weather.city","args":["$ip.city"],"as":"w"},
                {"action":"ask","args":["Which city?"],"as":""},
                {"action":"notes.add","args":["$later"],"as":"w","when":"later is yes"},
                {"action":"files.write","args":["a","b"],"as":"bad name"}]}""");

        List<String> problems = PlanValidator.problems(plan, CATALOG);

        assertEquals(List.of(
                "Step 1 (network.ip): network.ip takes no arguments: network.ip, got 1",
                "Step 2 (weather.city): \"$ip.city\" is not allowed. To take a part of a result, add an ask step",
                "Step 3 (ask): ask needs a question and at least one $name to look at",
                "Step 3 (ask): ask needs \"as\" to name its answer",
                "Step 4 (notes.add): $later is used before any step saves it with \"as\"",
                "Step 4 (notes.add): \"when\" must look like \"$name = value\" or \"$name != value\", got \"later is yes\"",
                "Step 4 (notes.add): $w is already used by an earlier step, pick another name",
                "Step 5 (files.write): There is no action 'files.write'",
                "Step 5 (files.write): \"as\" must be a simple name like weather, got \"bad name\""), problems);
        assertEquals(List.of("The plan has no steps"), PlanValidator.problems(new Plan(List.of()), CATALOG));
    }

    @Test
    void referencesFillWholeAndInsideText() {
        Map<String, String> values = Map.of("w", "+3 °C", "city", "Prague");

        assertEquals("+3 °C", References.fill("$w", values));
        assertEquals("Prague: +3 °C, $5. Done.", References.fill("$city: $w, $$5. Done.", values));
        assertThrows(IllegalStateException.class, () -> References.fill("$missing", values));
        assertTrue(References.condition("$x = Yes.").holds("yes"));
        assertTrue(References.condition("$x != no").holds("yes"));
        assertFalse(References.condition("$x = yes").holds("no"));
    }

    @Test
    void runnerSubstitutesAsksAndSkipsByCondition() {
        Plan plan = plan("""
                {"steps":[{"action":"network.ip","args":[],"as":"ip"},
                {"action":"ask","args":["Which city?","$ip"],"as":"city"},
                {"action":"weather.city","args":["$city"],"as":"w","when":"$city = Prague"},
                {"action":"notify.send","args":["Cold in $city"],"as":"n","when":"$city = Kyiv"}]}""");
        List<String> executed = new ArrayList<>();
        List<String> asked = new ArrayList<>();

        PlanRunner.Outcome outcome = new PlanRunner(CATALOG, (action, args) -> {
            executed.add(action + " " + args);
            return action.equals("network.ip") ? "Location: Prague, Czechia" : "+3 °C";
        }, (question, texts) -> {
            asked.add(question + " | " + texts);
            return "Prague /no_think";
        }, (number, step, args) -> true).run(plan);

        assertTrue(outcome.finished());
        assertEquals(List.of("network.ip []", "weather.city [Prague]"), executed);
        assertEquals(List.of("Which city? | [Location: Prague, Czechia]"), asked);
        assertEquals(PlanRunner.Status.SKIPPED, outcome.results().get(3).status());
        assertTrue(outcome.report().contains("2. ask → Prague"), outcome.report());
    }

    @Test
    void runnerAsksBeforeChangingAndStopsOnRefusalOrError() {
        Plan plan = plan("""
                {"steps":[{"action":"weather.city","args":["Kyiv"],"as":"w"},
                {"action":"notes.add","args":["$w"],"as":"n"},
                {"action":"notify.send","args":["done"],"as":"s"}]}""");
        List<String> gates = new ArrayList<>();

        PlanRunner.Outcome refused = new PlanRunner(CATALOG, (action, args) -> "-4 °C", (q, t) -> "",
                (number, step, args) -> {
                    gates.add(number + " " + step.action() + " " + args);
                    return false;
                }).run(plan);

        assertEquals(List.of("2 notes.add [-4 °C]"), gates);
        assertFalse(refused.finished());
        assertEquals(PlanRunner.Status.REFUSED, refused.results().get(1).status());

        PlanRunner.Outcome failed = new PlanRunner(CATALOG, (action, args) -> {
            throw new IllegalArgumentException("No such city");
        }, (q, t) -> "", (n, s, a) -> true).run(plan);
        assertEquals("1. weather.city failed: No such city", failed.report());
    }

    @Test
    void plannerRepairsAnInvalidPlan() throws Exception {
        Deque<String> replies = new ArrayDeque<>(List.of(
                "{\"steps\":[{\"action\":\"weather.city\",\"args\":[],\"as\":\"w\"}]}",
                "{\"steps\":[{\"action\":\"weather.city\",\"args\":[\"Kyiv\"],\"as\":\"w\"}]}"));
        List<String> lastMessages = new ArrayList<>();
        Chat chat = (messages, schema) -> {
            lastMessages.add(messages.get(messages.size() - 1).content());
            assertTrue(schema.toString().contains("\"ask\""), schema.toString());
            return replies.removeFirst();
        };

        Planner.Result result = new Planner(chat, CATALOG).plan("weather in Kyiv");

        assertTrue(result.valid());
        assertEquals(2, result.modelCalls());
        assertTrue(lastMessages.get(1).startsWith("The plan has problems:\n- Step 1 (weather.city): weather.city takes 1 argument"), lastMessages.get(1));
    }

    @Test
    void plannerGivesUpAfterTwoRepairs() throws Exception {
        Chat chat = (messages, schema) -> "{\"steps\":[]}";

        Planner.Result result = new Planner(chat, CATALOG).plan("x");

        assertFalse(result.valid());
        assertEquals(Planner.MAX_REPAIRS + 1, result.modelCalls());
    }

    @Test
    void askerReturnsOneCleanLine() throws Exception {
        PlanRunner.Asker asker = Planner.asker((messages, schema) -> {
            assertTrue(messages.get(1).content().contains("\"question\":\"Which city?\""), messages.get(1).content());
            return "{\"answer\":\" Prague\\nbecause…\"}";
        });

        assertEquals("Prague", asker.ask("Which city?", List.of("Location: Prague")));
        assertThrows(java.io.IOException.class, () -> Planner.asker((m, s) -> "{\"answer\":\"\"}").ask("q", List.of("t")));
    }
}
