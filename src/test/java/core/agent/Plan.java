package core.agent;

import java.util.List;

public record Plan(List<Step> steps) {

    public static final String ASK = "ask";

    public record Step(String action, List<String> args, String as, String when) {

        public Step {
            args = List.copyOf(args);
            as = as == null || as.isBlank() ? null : as.strip().replaceFirst("^\\$", "");
            when = when == null || when.isBlank() ? null : when.strip();
        }

        public boolean isAsk() {
            return action.equals(ASK);
        }

        public String show() {
            StringBuilder text = new StringBuilder(action);
            for (String arg : args) {
                String single = arg.replace("\n", " ⏎ ");
                text.append(' ').append(single.contains(" ") || single.isEmpty() ? "\"" + single + "\"" : single);
            }
            if (as != null) text.append(" → $").append(as);
            if (when != null) text.append("   (only if ").append(when).append(')');
            return text.toString();
        }
    }

    public Plan {
        steps = List.copyOf(steps);
    }
}
