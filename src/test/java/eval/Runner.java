package eval;

import com.fasterxml.jackson.databind.JsonNode;
import tools.ai.ChatEndpoint;

import java.io.IOException;
import java.util.List;

interface Runner {

    String name();

    Result run(EvalTask task) throws IOException;

    record Result(List<EvalTask.Call> calls, int modelCalls, String note) {}

    @FunctionalInterface
    interface Model {
        String reply(List<ChatEndpoint.Message> messages, JsonNode schema) throws IOException;
    }
}
