package core.agent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class PlanValidator {

    public static final int MAX_STEPS = 12;

    private PlanValidator() {}

    public static List<String> problems(Plan plan, ActionCatalog catalog) {
        List<String> problems = new ArrayList<>();
        if (plan.steps().isEmpty()) problems.add("The plan has no steps");
        if (plan.steps().size() > MAX_STEPS) problems.add("The plan has " + plan.steps().size() + " steps, the most is " + MAX_STEPS);
        Set<String> defined = new HashSet<>();
        for (int i = 0; i < plan.steps().size(); i++) {
            Plan.Step step = plan.steps().get(i);
            String where = "Step " + (i + 1) + " (" + step.action() + "): ";
            if (step.isAsk()) {
                if (step.args().size() < 2) problems.add(where + "ask needs a question and at least one $name to look at");
                else if (step.args().subList(1, step.args().size()).stream().allMatch(arg -> References.in(arg).isEmpty())) {
                    problems.add(where + "ask must look at an earlier result, e.g. [\"Which city?\", \"$ip\"]");
                }
                if (step.as() == null) problems.add(where + "ask needs \"as\" to name its answer");
            } else {
                String argProblem = catalog.checkArgs(step.action(), step.args());
                if (argProblem != null) problems.add(where + argProblem);
            }
            for (String arg : step.args()) {
                for (References.Reference reference : References.in(arg)) {
                    if (reference.field() != null) {
                        problems.add(where + "\"$" + reference.name() + "." + reference.field() + "\" is not allowed. To take a part of a result, add an ask step");
                    } else if (!defined.contains(reference.name())) {
                        problems.add(where + "$" + reference.name() + " is used before any step saves it with \"as\"");
                    }
                }
            }
            if (step.when() != null) {
                try {
                    References.Condition condition = References.condition(step.when());
                    if (!defined.contains(condition.name())) problems.add(where + "\"when\" uses $" + condition.name() + " before it is saved");
                } catch (IllegalArgumentException e) {
                    problems.add(where + e.getMessage());
                }
            }
            if (step.as() != null) {
                if (!References.NAME.matcher(step.as()).matches()) problems.add(where + "\"as\" must be a simple name like weather, got \"" + step.as() + "\"");
                else if (!defined.add(step.as())) problems.add(where + "$" + step.as() + " is already used by an earlier step, pick another name");
            }
        }
        return problems;
    }
}
