package eval;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

record EvalTask(String id, String goal, List<Step> expected, Map<String, Function<List<String>, String>> stubs) {

    record Call(String action, List<String> args) {
        @Override
        public String toString() {
            return action + (args.isEmpty() ? "" : " " + String.join(" | ", args));
        }
    }

    interface Arg {
        boolean matches(String value);

        boolean optional();

        String describe();
    }

    record Step(String action, List<Arg> args, boolean optional) {}

    static Step step(String action, Arg... args) {
        return new Step(action, List.of(args), false);
    }

    static Step optional(Step step) {
        return new Step(step.action(), step.args(), true);
    }

    static Arg is(String expected) {
        return arg("= " + expected, false, value -> value.strip().equalsIgnoreCase(expected));
    }

    static Arg has(String... parts) {
        return arg("contains " + String.join(" & ", parts), false, value -> {
            String lower = value.toLowerCase(Locale.ROOT);
            return Arrays.stream(parts).allMatch(part -> lower.contains(part.toLowerCase(Locale.ROOT)));
        });
    }

    static Arg oneOf(String... options) {
        return arg("one of " + String.join("/", options), false,
                value -> Arrays.stream(options).anyMatch(option -> value.strip().equalsIgnoreCase(option)));
    }

    static Arg any() {
        return arg("anything", false, value -> !value.isBlank());
    }

    static Arg maybe(Arg inner) {
        return arg("optional " + inner.describe(), true, inner::matches);
    }

    private static Arg arg(String description, boolean optional, java.util.function.Predicate<String> test) {
        return new Arg() {
            @Override public boolean matches(String value) { return value != null && test.test(value); }
            @Override public boolean optional() { return optional; }
            @Override public String describe() { return description; }
        };
    }

    String output(Call call) {
        Function<List<String>, String> stub = stubs.get(call.action());
        if (stub != null) return stub.apply(call.args());
        return "Done.";
    }

    String mismatch(List<Call> calls) {
        List<Integer> optional = new ArrayList<>();
        for (int i = 0; i < expected.size(); i++) if (expected.get(i).optional()) optional.add(i);
        String firstProblem = null;
        for (int mask = 0; mask < 1 << optional.size(); mask++) {
            List<Step> variant = new ArrayList<>();
            for (int i = 0; i < expected.size(); i++) {
                int index = optional.indexOf(i);
                if (index < 0 || (mask & 1 << index) != 0) variant.add(expected.get(i));
            }
            String problem = mismatch(variant, calls);
            if (problem == null) return null;
            if (mask == 0) firstProblem = problem;
        }
        return firstProblem;
    }

    private static String mismatch(List<Step> expected, List<Call> calls) {
        if (calls.size() != expected.size()) {
            return calls.size() + " actions instead of " + expected.size();
        }
        for (int i = 0; i < calls.size(); i++) {
            Call call = calls.get(i);
            Step step = expected.get(i);
            if (!call.action().equals(step.action())) return "step " + (i + 1) + ": " + call.action() + " instead of " + step.action();
            List<String> args = new ArrayList<>(call.args());
            int required = (int) step.args().stream().filter(a -> !a.optional()).count();
            if (args.size() < required || args.size() > step.args().size()) {
                return "step " + (i + 1) + ": " + args.size() + " arguments " + args;
            }
            for (int j = 0; j < args.size(); j++) {
                if (!step.args().get(j).matches(args.get(j))) {
                    return "step " + (i + 1) + " argument " + (j + 1) + ": '" + shorten(args.get(j)) + "', expected " + step.args().get(j).describe();
                }
            }
        }
        return null;
    }

    private static String shorten(String text) {
        String single = text.replace("\n", " / ");
        return single.length() > 60 ? single.substring(0, 60) + "…" : single;
    }
}
