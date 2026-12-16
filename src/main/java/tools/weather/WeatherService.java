package tools.weather;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.function.IntFunction;

import static core.ui.configs.ApiConfigs.getApiKey;


public class WeatherService {

    static final String API_KEY_NAME = "OPEN_WEATHER_API_KEY";
    private static final String BASE_URL = "https://api.openweathermap.org/data/2.5/weather?q=%s&units=metric&appid=%s";
    private static final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    private static final ObjectMapper mapper = new ObjectMapper();

    private WeatherService() {}

    public static WeatherData fetch(String city) throws IOException {
        String apiKey = getApiKey(API_KEY_NAME).orElseThrow(() ->
                new IllegalStateException(API_KEY_NAME + " is not set. Add it in settings → api."));

        String encodedCity = URLEncoder.encode(city, StandardCharsets.UTF_8);
        String url = String.format(BASE_URL, encodedCity, apiKey);
        return parseWeather(city, get(url, code -> weatherError(code, city)));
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
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .build();
        HttpResponse<String> response;
        try {
            response = client.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Weather request was interrupted", e);
        }
        if (response.statusCode() / 100 != 2) {
            throw new IOException(errorText.apply(response.statusCode()));
        }
        return response.body();
    }

    private static JsonNode required(JsonNode root, String field) throws IOException {
        JsonNode node = root.get(field);
        if (node == null || node.isNull()) {
            throw new IOException("Unexpected response: missing '" + field + "'");
        }
        return node;
    }
}
