package core.agent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class PlanRunner {

    public interface Executor {
        String run(String action, List<String> args) throws Exception;
    }

    public interface Asker {
        String ask(String question, List<String> texts) throws Exception;
    }

    public interface Gate {
        boolean allow(int number, Plan.Step step, List<String> args);
    }

    public enum Status { DONE, SKIPPED, FAILED, REFUSED }

    public record StepResult(int number, Plan.Step step, List<String> args, Status status, String output) {}

    public record Outcome(List<StepResult> results, boolean finished) {

        public String report() {
            List<String> lines = new ArrayList<>();
            for (StepResult result : results) {
                String head = result.number() + ". " + result.step().action();
                switch (result.status()) {
                    case DONE -> lines.add(head + (result.step().isAsk() ? " → " + result.output() : "\n" + indent(result.output())));
                    case SKIPPED -> lines.add(head + " skipped (" + result.step().when() + " is not true)");
                    case FAILED -> lines.add(head + " failed: " + result.output());
                    case REFUSED -> lines.add(head + " not run: " + result.output());
                }
            }
            return String.join("\n", lines);
        }

        private static String indent(String text) {
            return text.isBlank() ? "   (no output)" : "   " + text.strip().replace("\n", "\n   ");
        }
    }

    private final ActionCatalog catalog;
    private final Executor executor;
    private final Asker asker;
    private final Gate gate;

    public PlanRunner(ActionCatalog catalog, Executor executor, Asker asker, Gate gate) {
        this.catalog = catalog;
        this.executor = executor;
        this.asker = asker;
        this.gate = gate;
    }

    public Outcome run(Plan plan) {
        Map<String, String> values = new HashMap<>();
        List<StepResult> results = new ArrayList<>();
        for (int i = 0; i < plan.steps().size(); i++) {
            int number = i + 1;
            Plan.Step step = plan.steps().get(i);
            if (step.when() != null) {
                References.Condition condition = References.condition(step.when());
                String answer = values.get(condition.name());
                if (answer == null || !condition.holds(answer)) {
                    results.add(new StepResult(number, step, List.of(), Status.SKIPPED, ""));
                    continue;
                }
            }
            List<String> args;
            try {
                args = new ArrayList<>();
                for (String arg : step.args()) args.add(References.fill(arg, values));
            } catch (IllegalStateException e) {
                results.add(new StepResult(number, step, List.of(), Status.FAILED, e.getMessage() + " (its step was skipped)"));
                return new Outcome(results, false);
            }
            boolean changes = !step.isAsk() && catalog.find(step.action()).map(ActionCatalog.Entry::changes).orElse(true);
            if (changes && !gate.allow(number, step, args)) {
                results.add(new StepResult(number, step, args, Status.REFUSED, "it changes things and was not confirmed"));
                return new Outcome(results, false);
            }
            String output;
            try {
                output = step.isAsk()
                        ? ModelText.clean(asker.ask(args.get(0), args.subList(1, args.size()))).strip()
                        : executor.run(step.action(), args);
            } catch (Exception e) {
                String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                results.add(new StepResult(number, step, args, Status.FAILED, message));
                return new Outcome(results, false);
            }
            if (step.as() != null) values.put(step.as(), output == null ? "" : output.strip());
            results.add(new StepResult(number, step, args, Status.DONE, output == null ? "" : output));
        }
        return new Outcome(results, true);
    }
}
