package tools.calc;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

final class Units {

    enum Kind { LENGTH, MASS, VOLUME, AREA, TIME, SPEED, DATA, TEMPERATURE }

    record Unit(String symbol, Kind kind, double factor) {}

    private static final Map<String, Unit> UNITS = new HashMap<>();
    private static final Map<Kind, List<String>> SYMBOLS = new LinkedHashMap<>();

    static {
        add(Kind.LENGTH, "mm", 0.001, "millimeter", "millimeters", "millimetre", "millimetres");
        add(Kind.LENGTH, "cm", 0.01, "centimeter", "centimeters", "centimetre", "centimetres");
        add(Kind.LENGTH, "m", 1, "meter", "meters", "metre", "metres");
        add(Kind.LENGTH, "km", 1000, "kilometer", "kilometers", "kilometre", "kilometres");
        add(Kind.LENGTH, "in", 0.0254, "inch", "inches", "\"");
        add(Kind.LENGTH, "ft", 0.3048, "foot", "feet", "'");
        add(Kind.LENGTH, "yd", 0.9144, "yard", "yards");
        add(Kind.LENGTH, "mi", 1609.344, "mile", "miles");
        add(Kind.LENGTH, "nmi", 1852, "nauticalmile", "nauticalmiles");

        add(Kind.MASS, "mg", 1e-6, "milligram", "milligrams");
        add(Kind.MASS, "g", 0.001, "gram", "grams");
        add(Kind.MASS, "kg", 1, "kilogram", "kilograms", "kilo", "kilos");
        add(Kind.MASS, "t", 1000, "tonne", "tonnes", "ton", "tons");
        add(Kind.MASS, "oz", 0.028349523125, "ounce", "ounces");
        add(Kind.MASS, "lb", 0.45359237, "lbs", "pound", "pounds");
        add(Kind.MASS, "st", 6.35029318, "stone", "stones");

        add(Kind.VOLUME, "ml", 0.001, "milliliter", "milliliters", "millilitre", "millilitres");
        add(Kind.VOLUME, "l", 1, "liter", "liters", "litre", "litres");
        add(Kind.VOLUME, "m3", 1000, "m³", "cubicmeter", "cubicmeters");
        add(Kind.VOLUME, "tsp", 0.00492892159375, "teaspoon", "teaspoons");
        add(Kind.VOLUME, "tbsp", 0.01478676478125, "tablespoon", "tablespoons");
        add(Kind.VOLUME, "cup", 0.2365882365, "cups");
        add(Kind.VOLUME, "floz", 0.0295735295625, "fluidounce", "fluidounces");
        add(Kind.VOLUME, "pt", 0.473176473, "pint", "pints");
        add(Kind.VOLUME, "qt", 0.946352946, "quart", "quarts");
        add(Kind.VOLUME, "gal", 3.785411784, "gallon", "gallons");

        add(Kind.AREA, "cm2", 1e-4, "cm²");
        add(Kind.AREA, "m2", 1, "m²", "sqm");
        add(Kind.AREA, "km2", 1e6, "km²");
        add(Kind.AREA, "ha", 1e4, "hectare", "hectares");
        add(Kind.AREA, "acre", 4046.8564224, "acres", "ac");
        add(Kind.AREA, "ft2", 0.09290304, "ft²", "sqft");
        add(Kind.AREA, "mi2", 2589988.110336, "mi²");

        add(Kind.TIME, "ms", 0.001, "millisecond", "milliseconds");
        add(Kind.TIME, "s", 1, "sec", "secs", "second", "seconds");
        add(Kind.TIME, "min", 60, "mins", "minute", "minutes");
        add(Kind.TIME, "h", 3600, "hr", "hrs", "hour", "hours");
        add(Kind.TIME, "d", 86400, "day", "days");
        add(Kind.TIME, "week", 604800, "weeks", "wk");
        add(Kind.TIME, "year", 31557600, "years", "yr");

        add(Kind.SPEED, "m/s", 1, "mps");
        add(Kind.SPEED, "km/h", 1 / 3.6, "kmh", "kph");
        add(Kind.SPEED, "mph", 0.44704);
        add(Kind.SPEED, "knot", 0.514444444, "knots", "kn", "kt");

        add(Kind.DATA, "bit", 0.125, "bits");
        add(Kind.DATA, "B", 1, "b", "byte", "bytes");
        add(Kind.DATA, "KB", 1e3, "kb", "kilobyte", "kilobytes");
        add(Kind.DATA, "MB", 1e6, "mb", "megabyte", "megabytes");
        add(Kind.DATA, "GB", 1e9, "gb", "gigabyte", "gigabytes");
        add(Kind.DATA, "TB", 1e12, "tb", "terabyte", "terabytes");
        add(Kind.DATA, "KiB", 1024, "kib");
        add(Kind.DATA, "MiB", 1048576, "mib");
        add(Kind.DATA, "GiB", 1073741824, "gib");
        add(Kind.DATA, "TiB", 1099511627776.0, "tib");

        add(Kind.TEMPERATURE, "°C", 0, "c", "celsius", "°c", "degc");
        add(Kind.TEMPERATURE, "°F", 0, "f", "fahrenheit", "°f", "degf");
        add(Kind.TEMPERATURE, "K", 0, "k", "kelvin", "kelvins");
    }

    private Units() {}

    static String convert(String valueText, String fromText, String toText) {
        double value = Calculator.evaluate(valueText);
        Unit from = find(fromText);
        Unit to = find(toText);
        if (from.kind() != to.kind()) {
            throw new IllegalArgumentException("Cannot convert " + name(from.kind()) + " (" + from.symbol() + ") to "
                    + name(to.kind()) + " (" + to.symbol() + ")");
        }
        double result = from.kind() == Kind.TEMPERATURE
                ? fromKelvin(toKelvin(value, from), to)
                : value * from.factor() / to.factor();
        return Calculator.format(value, 10) + " " + from.symbol() + " = " + Calculator.format(result, 6) + " " + to.symbol();
    }

    static Unit find(String text) {
        String key = text.strip().replace(" ", "").replace("^2", "2").replace("^3", "3");
        Unit unit = UNITS.get(key);
        if (unit == null) unit = UNITS.get(key.toLowerCase(Locale.ROOT));
        if (unit == null) {
            throw new IllegalArgumentException("Unknown unit '" + text + "'. Known: " + SYMBOLS.values().stream()
                    .flatMap(List::stream).collect(Collectors.joining(" ")));
        }
        return unit;
    }

    private static double toKelvin(double value, Unit unit) {
        double kelvin = switch (unit.symbol()) {
            case "°C" -> value + 273.15;
            case "°F" -> (value - 32) * 5 / 9 + 273.15;
            default -> value;
        };
        if (kelvin < -1e-9) throw new IllegalArgumentException("That is below absolute zero");
        return kelvin;
    }

    private static double fromKelvin(double kelvin, Unit unit) {
        return switch (unit.symbol()) {
            case "°C" -> kelvin - 273.15;
            case "°F" -> (kelvin - 273.15) * 9 / 5 + 32;
            default -> kelvin;
        };
    }

    private static String name(Kind kind) {
        return kind.name().toLowerCase(Locale.ROOT);
    }

    private static void add(Kind kind, String symbol, double factor, String... aliases) {
        Unit unit = new Unit(symbol, kind, factor);
        UNITS.put(symbol, unit);
        if (!UNITS.containsKey(symbol.toLowerCase(Locale.ROOT)) || symbol.equals(symbol.toLowerCase(Locale.ROOT))) {
            UNITS.putIfAbsent(symbol.toLowerCase(Locale.ROOT), unit);
        }
        for (String alias : aliases) UNITS.put(alias, unit);
        SYMBOLS.computeIfAbsent(kind, k -> new java.util.ArrayList<>()).add(symbol);
    }
}
