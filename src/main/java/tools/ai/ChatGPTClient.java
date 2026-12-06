package tools.ai;

import com.theokanning.openai.service.OpenAiService;
import com.theokanning.openai.completion.chat.ChatCompletionRequest;
import com.theokanning.openai.completion.chat.ChatMessage;
import core.ui.configs.TextConfigs;
import lombok.Getter;
import lombok.Setter;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.Optional;

import static core.ui.configs.ApiConfigs.getApiKey;

public class ChatGPTClient {
    @Getter
    private static String model = "gpt-3.5-turbo";
    @Getter @Setter
    private static int maxTokens = 500;
    @Getter @Setter
    private static double temperature = 1.2;

    public static @NotNull String sendMessage(String message) {
        Optional<String> apiKey = getApiKey("OPENAI_API_KEY");
        if (apiKey.isEmpty()) {
            return "Error: OPENAI_API_KEY is not set. Add it in settings → api.";
        }

        try {
            OpenAiService service = new OpenAiService(apiKey.get());

            ChatCompletionRequest request = ChatCompletionRequest.builder()
                    .model(model)
                    .messages(Collections.singletonList(new ChatMessage("user", message)))
                    .maxTokens(maxTokens)
                    .temperature(temperature)
                    .build();

            String response = service.createChatCompletion(request)
                    .getChoices()
                    .get(0)
                    .getMessage()
                    .getContent();

            return TextConfigs.formatResponse(response, 95, "");
        } catch (Exception e) {
            return "Error: Failed to get response from ChatGPT: " + e.getMessage();
        }
    }
}