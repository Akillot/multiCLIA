package tools.weather;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class WeatherServiceTest {

    private static String fixture(String path) throws IOException {
        try (InputStream in = WeatherServiceTest.class.getResourceAsStream(path)) {
            assertNotNull(in, "missing test resource " + path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void parsesOpenWeatherResponse() throws IOException {
        WeatherData weather = WeatherService.parseWeather("Kyiv", fixture("/weather/openweather-kyiv.json"));

        assertEquals(new WeatherData("Kyiv", "overcast clouds", -1.5, 3.4, 86, 1018.0), weather);
    }

    @Test
    void missingFieldIsReportedByName() {
        IOException e = assertThrows(IOException.class,
                () -> WeatherService.parseWeather("Kyiv", "{\"weather\":[{\"description\":\"rain\"}]}"));

        assertTrue(e.getMessage().contains("'main'"), e.getMessage());
    }

    @Test
    void parsesGeoIpResponse() throws IOException {
        Location location = WeatherService.parseLocation("{\"status\":\"success\",\"country\":\"Ukraine\",\"city\":\"Kyiv\"}");

        assertEquals(new Location("Kyiv", "Ukraine"), location);
    }

    @Test
    void invalidJsonIsAnIoError() {
        assertThrows(IOException.class, () -> WeatherService.parseLocation("not json"));
    }

    @Test
    void httpErrorsExplainWhatToDo() {
        assertTrue(WeatherService.weatherError(401, "Kyiv").contains("OPEN_WEATHER_API_KEY"));
        assertTrue(WeatherService.weatherError(401, "Kyiv").contains("settings"));
        assertTrue(WeatherService.weatherError(404, "Kyivv").contains("'Kyivv'"));
        assertTrue(WeatherService.weatherError(429, "Kyiv").contains("limit"));
        assertTrue(WeatherService.weatherError(500, "Kyiv").contains("500"));
    }
}
