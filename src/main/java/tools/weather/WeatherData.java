package tools.weather;

public record WeatherData(String city,
                          String description,
                          double temperature,
                          double windSpeed,
                          int humidity,
                          double pressure) {
}
