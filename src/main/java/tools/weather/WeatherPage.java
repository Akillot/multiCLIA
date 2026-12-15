package tools.weather;

import core.Page;
import core.app.Command;
import core.app.Action;
import core.app.Param;

import java.util.List;
import java.util.function.Consumer;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;

import static core.ui.configs.DisplayManager.readLine;
import static core.CommandManager.*;
import static core.ui.configs.AppearanceConfigs.*;
import static core.ui.configs.DisplayManager.clearTerminal;
import static core.ui.configs.DisplayManager.displayLogo;
import static core.ui.configs.TextConfigs.*;
import static java.lang.System.out;

public class WeatherPage extends Page {

    public WeatherPage() {
        super("weather", "Weather", "Weather by city or your location");
    }

    @Override
    public List<Command> commands() {
        return List.of(
                Command.of("local", "Weather at your location (by IP)", () -> {
                    insertControlChars('n', 1);
                    getWeatherByIP();
                }),
                Command.of("city", "Weather in a city", WeatherPage::askCityWeather));
    }

    private static void askCityWeather() {
        insertControlChars('n', 1);
        out.print(alignment(getDefaultTextAlignment())
                + getColor(getLayoutColor()) + "Enter city name: ");

        String city = readLine().trim();
        if (!city.isEmpty()) {
            getWeather(city);
        } else {
            message("City name cannot be empty!",
                    getRejectionColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::println);
        }
    }

    @Override
    public List<Action> actions() {
        return List.of(
                new Action(
                        "city",
                        "Current weather in a city",
                        List.of(Param.required("city", "City name")),
                        args -> describe(WeatherService.fetch(args.require("city")))),
                new Action(
                        "local",
                        "Current weather at your location (by IP)",
                        List.of(),
                        args -> describe(WeatherService.fetch(WeatherService.locate().city()))));
    }

    static String describe(WeatherData weather) {
        return weather.city() + ": " + weather.description()
                + ", " + weather.temperature() + "°C"
                + ", wind " + weather.windSpeed() + " m/s"
                + ", humidity " + weather.humidity() + "%"
                + ", pressure " + weather.pressure() + " hPa";
    }

    private static final Path currentDirectory = Paths.get("").toAbsolutePath();

    private static final String[] WEATHER_ASCII_LOGO = {
            "╔═══════════════════════════════════════════════════════════════╗",
            "║                                                               ║",
            "║  ██╗    ██╗███████╗ █████╗ ████████╗██╗  ██╗███████╗██████╗   ║",
            "║  ██║    ██║██╔════╝██╔══██╗╚══██╔══╝██║  ██║██╔════╝██╔══██╗  ║",
            "║  ██║ █╗ ██║█████╗  ███████║   ██║   ███████║█████╗  ██████╔╝  ║",
            "║  ██║███╗██║██╔══╝  ██╔══██║   ██║   ██╔══██║██╔══╝  ██╔══██╗  ║",
            "║  ╚███╔███╔╝███████╗██║  ██║   ██║   ██║  ██║███████╗██║  ██║  ║",
            "║   ╚══╝╚══╝ ╚══════╝╚═╝  ╚═╝   ╚═╝   ╚═╝  ╚═╝╚══════╝╚═╝  ╚═╝  ║",
            "║                                                               ║",
            "╚═══════════════════════════════════════════════════════════════╝"
    };


    @Override
    protected void drawPage() {
        marginBorder(1, 2);
        clearTerminal();
        displayLogo(getDefaultTextAlignment(), WEATHER_ASCII_LOGO);
        insertControlChars('n', 1);

        displayListOfCommands();
    }

    private static void getWeather(String city) {
        try {
            printWeather(WeatherService.fetch(city));
        } catch (IllegalStateException e) {
            printError(e.getMessage());
        } catch (IOException e) {
            insertControlChars('n', 1);
            printError("Error fetching weather data: " + e.getMessage());
        }
    }

    private static void getWeatherByIP() {
        Location location;
        try {
            location = WeatherService.locate();
        } catch (IOException e) {
            printError("Error fetching location data: " + e.getMessage());
            return;
        }

        message("📍 Your location: " + location.city() + ", " + location.country(),
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::print);

        getWeather(location.city());
    }

    private static void printWeather(WeatherData weather) {
        insertControlChars('n', 1);
        printLine("🌤  Weather in " + weather.city() + ":", out::print);
        printLine("🌡  Temperature: " + weather.temperature() + "°C", out::print);
        printLine("💨  Wind Speed: " + weather.windSpeed() + " m/s", out::print);
        printLine("💧  Humidity: " + weather.humidity() + "%", out::print);
        printLine("🔽  Pressure: " + weather.pressure() + " hPa", out::println);
    }

    private static void printLine(String text, Consumer<String> printMethod) {
        message(text, getLayoutColor(), getDefaultTextAlignment(), getDefaultDelay(), printMethod);
    }

    private static void printError(String text) {
        message(text, getRejectionColor(), getDefaultTextAlignment(), getDefaultDelay(), out::println);
    }
}