package core.agent;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class DoTask {

    static final int SHOWN_LINES = 40;

    public interface Console {
        boolean interactive();

        void show(String text);

        Optional<String> ask(String prompt);
    }

    private final Chat chat;
    private final ActionCatalog catalog;
    private final StepLoop.Executor executor;
    private final Console console;

    public DoTask(Chat chat, ActionCatalog catalog, StepLoop.Executor executor, Console console) {
        this.chat = chat;
        this.catalog = catalog;
        this.executor = executor;
        this.console = console;
    }

    public record Report(String headline, boolean finished, String steps) {

        public String text() {
            return steps.isEmpty() ? headline : headline + "\n\n" + steps;
        }
    }

    public String run(String goal) throws IOException {
        return report(goal).text();
    }

    public Report report(String goal) throws IOException {
        int[] number = {0};
        boolean[] confirmed = {false};
        StepLoop.Gate gate = (action, args) -> {
            if (!console.interactive()) return false;
            String answer = console.ask("  " + (number[0] + 1) + ". " + call(action, args) + "  ⚠ changes things. Run it? [y/N] ")
                    .orElse("n").strip().toLowerCase(Locale.ROOT);
            confirmed[0] = answer.startsWith("y") || answer.startsWith("д");
            return confirmed[0];
        };
        StepLoop.Listener listener = new StepLoop.Listener() {
            @Override
            public void started(String action, List<String> args) {
                number[0]++;
                if (confirmed[0]) {
                    confirmed[0] = false;
                    return;
                }
                console.show("  " + number[0] + ". " + call(action, args));
            }

            @Override
            public void finished(StepLoop.Step step) {
                if (!step.ok()) console.show("     failed: " + step.output());
            }
        };
        StepLoop.Outcome outcome = new StepLoop(chat, catalog, executor, gate, listener).run(goal);
        return report(outcome, console.interactive());
    }

    static Report report(StepLoop.Outcome outcome, boolean interactive) {
        String headline;
        if (outcome.finished()) {
            headline = outcome.summary().isBlank() ? "Done." : outcome.summary();
        } else {
            headline = "Not finished: " + outcome.note();
            if (!interactive && outcome.note().contains("was not allowed")) {
                headline += "\nSteps that change things run only after you confirm them, so start ai.do in a terminal";
            }
        }
        List<String> lines = new ArrayList<>();
        List<StepLoop.Step> done = outcome.succeeded();
        if (!done.isEmpty()) {
            for (int i = 0; i < done.size(); i++) {
                StepLoop.Step step = done.get(i);
                lines.add((i + 1) + ". " + call(step.action(), step.args()));
                String output = step.output().strip();
                List<String> outputLines = output.lines().toList();
                if (outputLines.size() > SHOWN_LINES) {
                    output = String.join("\n", outputLines.subList(0, SHOWN_LINES))
                            + "\n… " + (outputLines.size() - SHOWN_LINES) + " more lines";
                }
                if (!output.isEmpty()) lines.add("   " + output.replace("\n", "\n   "));
            }
        }
        return new Report(headline, outcome.finished(), String.join("\n", lines));
    }

    static String call(String action, List<String> args) {
        StringBuilder text = new StringBuilder(action);
        for (String arg : args) {
            String single = arg.replace("\n", " ⏎ ");
            if (single.length() > 60) single = single.substring(0, 60) + "…";
            text.append(' ').append(single.contains(" ") ? "\"" + single + "\"" : single);
        }
        return text.toString();
    }
}
