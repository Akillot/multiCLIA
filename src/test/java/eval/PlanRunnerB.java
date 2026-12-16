package eval;

import core.agent.ActionCatalog;
import core.agent.Chat;
import core.agent.PlanRunner;
import core.agent.Planner;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

final class PlanRunnerB implements Runner {

    private final Chat chat;
    private final ActionCatalog catalog;

    PlanRunnerB(Chat chat, ActionCatalog catalog) {
        this.chat = chat;
        this.catalog = catalog;
    }

    @Override
    public String name() {
        return "B-plan";
    }

    @Override
    public Result run(EvalTask task) throws IOException {
        int[] modelCalls = {0};
        Chat counting = (messages, schema) -> {
            modelCalls[0]++;
            return chat.reply(messages, schema);
        };
        Planner.Result planned = new Planner(counting, catalog).plan(task.goal());
        List<String> transcript = new ArrayList<>();
        planned.plan().steps().forEach(step -> transcript.add("plan: " + step.show()));
        if (!planned.valid()) {
            transcript.add("invalid: " + planned.problems());
            return new Result(List.of(), modelCalls[0], "invalid plan", transcript);
        }
        List<EvalTask.Call> calls = new ArrayList<>();
        PlanRunner runner = new PlanRunner(catalog, (action, args) -> {
            EvalTask.Call call = new EvalTask.Call(action, List.copyOf(args));
            calls.add(call);
            return task.output(call);
        }, Planner.asker(counting), (number, step, args) -> true);
        PlanRunner.Outcome outcome = runner.run(planned.plan());
        outcome.results().stream().filter(r -> r.step().isAsk() || r.status() != PlanRunner.Status.DONE)
                .forEach(r -> transcript.add("run: " + r.number() + " " + r.status() + " " + r.output()));
        return new Result(calls, modelCalls[0], outcome.finished() ? "done" : "stopped", transcript);
    }
}
