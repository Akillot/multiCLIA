package tools.weather;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.function.IntFunction;

import static core.ui.configs.ApiConfigs.getApiKey;


public class WeatherService {

    static final String API_KEY_NAME = "OPEN_WEATHER_API_KEY";
    private static final String BASE_URL = "https://api.openweathermap.org/data/2.5/weather?q=%s&units=metric&appid=%s";
    private static final String GEO_IP_URL = "http://ip-api.com/json";
    private static final OkHttpClient client = new OkHttpClient();
    private static final ObjectMapper mapper = new ObjectMapper();

    private WeatherService() {}

    public static WeatherData fetch(String city) throws IOException {
        String apiKey = getApiKey(API_KEY_NAME).orElseThrow(() ->
                new IllegalStateException(API_KEY_NAME + " is not set. Add it in settings → api."));

        String encodedCity = URLEncoder.encode(city, StandardCharsets.UTF_8);
        String url = String.format(BASE_URL, encodedCity, apiKey);
        return parseWeather(city, get(url, code -> weatherError(code, city)));
    }

    public static Location locate() throws IOException {
        return parseLocation(get(GEO_IP_URL, code -> "Unable to determine location. HTTP Code: " + code));
    }

    static WeatherData parseWeather(String city, String json) throws IOException {
        JsonNode root = mapper.readTree(json);
        return new WeatherData(
                city,
                required(root, "weather").get(0).get("description").asText(),
                required(root, "main").get("temp").asDouble(),
                required(root, "wind").get("speed").asDouble(),
                required(root, "main").get("humidity").asInt(),
                required(root, "main").get("pressure").asDouble());
    }

    static Location parseLocation(String json) throws IOException {
        JsonNode root = mapper.readTree(json);
        return new Location(required(root, "city").asText(), required(root, "country").asText());
    }

    static String weatherError(int code, String city) {
        return switch (code) {
            case 401 -> "OpenWeather rejected " + API_KEY_NAME
                    + ". Replace it in settings → api. A new key can take a few hours to start working";
            case 404 -> "City '" + city + "' was not found";
            case 429 -> "OpenWeather request limit is reached. Try again later";
            default -> "Unable to fetch weather data. HTTP Code: " + code;
        };
    }

    private static String get(String url, IntFunction<String> errorText) throws IOException {
        Request request = new Request.Builder().url(url).build();
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                throw new IOException(errorText.apply(response.code()));
            }
            return response.body().string();
        }
    }

    private static JsonNode required(JsonNode root, String field) throws IOException {
        JsonNode node = root.get(field);
        if (node == null || node.isNull()) {
            throw new IOException("Unexpected response: missing '" + field + "'");
        }
        return node;
    }
}
