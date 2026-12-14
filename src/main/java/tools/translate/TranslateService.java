package tools.translate;

import com.deepl.api.DeepLException;
import com.deepl.api.Translator;

import java.util.Locale;

import static core.ui.configs.ApiConfigs.getApiKey;

public final class TranslateService {

    static final String API_KEY_NAME = "DEEPL_API_KEY";

    private TranslateService() {}

    public static String translate(String text, String targetLanguage) throws DeepLException, InterruptedException {
        String apiKey = getApiKey(API_KEY_NAME).orElseThrow(() ->
                new IllegalStateException(API_KEY_NAME + " is not set. Add it in settings → api."));
        return new Translator(apiKey).translateText(text, null, targetLanguage.toUpperCase(Locale.ROOT)).getText();
    }
}
