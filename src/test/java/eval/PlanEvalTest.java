package eval;

import core.agent.ActionCatalog;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import core.agent.Chat;
import tools.ai.ChatEndpoint;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

class PlanEvalTest {

    @Test
    void runEval() throws Exception {
        String modelName = System.getProperty("eval.model");
        Assumptions.assumeTrue(modelName != null && !modelName.isBlank(), "run with -Deval.model=qwen3:8b");
        URI endpoint = URI.create(System.getProperty("eval.endpoint", "http://localhost:11434"));
        int runs = Integer.parseInt(System.getProperty("eval.runs", "3"));
        Boolean think = Boolean.valueOf(System.getProperty("eval.think", "false"));
        List<String> only = Arrays.stream(System.getProperty("eval.tasks", "").split(",")).filter(s -> !s.isBlank()).toList();

        ChatEndpoint endpointChat = new ChatEndpoint("eval", endpoint, modelName, Duration.ofSeconds(120));
        Chat model = (messages, schema) -> endpointChat.reply(messages.stream()
                .map(m -> new ChatEndpoint.Message(m.role(), m.content())).toList(), schema, think, Duration.ofSeconds(120));
        ActionCatalog catalog = ActionCatalog.of(core.commands.CommandHandler.createRegistry());
        for (String runnerName : System.getProperty("eval.runner", "B").split(",")) {
            Runner runner = runnerName.strip().equalsIgnoreCase("A") ? new ReactRunner(model, catalog) : new PlanRunnerB(model, catalog);
            evaluate(runner, catalog, modelName, think, runs, only);
        }
    }

    private static void evaluate(Runner runner, ActionCatalog catalog, String modelName, Boolean think, int runs, List<String> only)
            throws Exception {

        List<String> report = new ArrayList<>();
        report.add("# Eval " + runner.name() + " · " + modelName + " · think=" + think + " · " + runs + " runs · "
                + catalog.entries().size() + " actions");
        report.add("");
        int passed = 0;
        int total = 0;
        int hardPassed = 0;
        int hardTotal = 0;
        long totalMillis = 0;
        int totalModelCalls = 0;
        for (EvalTask task : EvalTasks.ALL) {
            if (!only.isEmpty() && !only.contains(task.id())) continue;
            int taskPassed = 0;
            List<String> failures = new ArrayList<>();
            for (int run = 0; run < runs; run++) {
                long start = System.nanoTime();
                String verdict;
                int modelCalls = 0;
                try {
                    Runner.Result result = runner.run(task);
                    modelCalls = result.modelCalls();
                    String mismatch = task.mismatch(result.calls());
                    verdict = mismatch == null ? null : mismatch + " ⟵ " + result.calls() + " (" + result.note() + ")";
                    if (mismatch != null && Boolean.getBoolean("eval.transcript")) {
                        verdict += "\n" + String.join("\n", result.transcript().stream()
                                .map(line -> "        " + (line.length() > 400 ? line.substring(0, 400) + "…" : line)).toList());
                    }
                } catch (Exception e) {
                    verdict = "error: " + e.getMessage();
                }
                totalMillis += (System.nanoTime() - start) / 1_000_000;
                totalModelCalls += modelCalls;
                total++;
                boolean hard = task.id().startsWith("hard-");
                if (hard) hardTotal++;
                if (verdict == null) {
                    taskPassed++;
                    passed++;
                    if (hard) hardPassed++;
                } else {
                    failures.add(verdict);
                }
            }
            String line = String.format(Locale.ROOT, "%-26s %d/%d", task.id(), taskPassed, runs);
            System.out.println(line);
            report.add("- `" + line + "`");
            failures.forEach(failure -> {
                System.out.println("      " + failure);
                report.add("    - " + failure.replace("\n", " / "));
            });
        }
        String summary = String.format(Locale.ROOT, "TOTAL %d/%d = %.0f%% · simple %d/%d · hard %d/%d · avg %.1f s and %.1f model calls per task",
                passed, total, 100.0 * passed / Math.max(total, 1), passed - hardPassed, total - hardTotal, hardPassed, hardTotal, totalMillis / 1000.0 / Math.max(total, 1),
                (double) totalModelCalls / Math.max(total, 1));
        System.out.println(summary);
        report.add("");
        report.add("**" + summary + "**");

        Path dir = Path.of("target", "eval");
        Files.createDirectories(dir);
        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        Path file = dir.resolve(runner.name() + "-" + modelName.replace(':', '_') + "-" + stamp + ".md");
        Files.writeString(file, String.join("\n", report) + "\n", StandardCharsets.UTF_8);
        System.out.println("Report: " + file.toAbsolutePath());
    }
}
