package eval;

import core.agent.ActionCatalog;
import core.agent.Chat;
import core.agent.StepLoop;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

final class ReactRunner implements Runner {

    private final Chat model;
    private final ActionCatalog catalog;

    ReactRunner(Chat model, ActionCatalog catalog) {
        this.model = model;
        this.catalog = catalog;
    }

    @Override
    public String name() {
        return "A-steps";
    }

    @Override
    public Result run(EvalTask task) throws IOException {
        List<String> transcript = new ArrayList<>();
        Chat recording = (messages, schema) -> {
            String reply = model.reply(messages, schema);
            transcript.add("model: " + reply);
            return reply;
        };
        StepLoop.Outcome outcome = new StepLoop(recording, catalog,
                (action, args) -> task.output(new EvalTask.Call(action, List.copyOf(args))),
                (action, args) -> true,
                (action, args) -> { }).run(task.goal());
        List<EvalTask.Call> calls = outcome.succeeded().stream()
                .map(step -> new EvalTask.Call(step.action(), step.args())).toList();
        return new Result(calls, outcome.modelCalls(), outcome.finished() ? "done" : outcome.note(), transcript);
    }
}
