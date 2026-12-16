package tools.translate;

import com.deepl.api.DeepLException;
import com.deepl.api.Translator;

import java.io.IOException;
import java.util.Locale;
import java.util.Optional;

import static core.ui.configs.ApiConfigs.getApiKey;

public final class TranslateService {

    static final String API_KEY_NAME = "DEEPL_API_KEY";

    private TranslateService() {}

    public static String translate(String text, String targetLanguage) throws DeepLException, InterruptedException, IOException {
        Optional<String> apiKey = getApiKey(API_KEY_NAME);
        if (apiKey.isEmpty()) return LocalTranslator.translate(text, targetLanguage);
        return new Translator(apiKey.get()).translateText(text, null, targetLanguage.toUpperCase(Locale.ROOT)).getText();
    }
}
