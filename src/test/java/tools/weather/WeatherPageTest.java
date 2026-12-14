package tools.weather;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WeatherPageTest {

    @Test
    void describesWeatherInOneLine() {
        WeatherData weather = new WeatherData("Kyiv", "clear sky", 12.5, 3.4, 60, 1015.0);

        assertEquals("Kyiv: clear sky, 12.5°C, wind 3.4 m/s, humidity 60%, pressure 1015.0 hPa",
                WeatherPage.describe(weather));
    }
}
