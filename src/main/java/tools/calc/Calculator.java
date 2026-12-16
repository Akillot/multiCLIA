package tools.calc;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

final class Calculator {

    private static final int MAX_LENGTH = 500;
    private static final int MAX_DEPTH = 100;

    private final String text;
    private int position;
    private int depth;

    private Calculator(String text) {
        this.text = text;
    }

    static double evaluate(String expression) {
        String prepared = expression.strip()
                .replace('×', '*').replace('·', '*').replace('÷', '/').replace('−', '-').replace("**", "^")
                .replaceAll("(?i)%\\s*of\\b", "% *");
        if (prepared.isEmpty()) throw new IllegalArgumentException("The expression is empty");
        if (prepared.length() > MAX_LENGTH) throw new IllegalArgumentException("The expression is too long");
        Calculator calculator = new Calculator(prepared);
        double value = calculator.expression();
        calculator.skipSpaces();
        if (calculator.position < prepared.length()) {
            throw calculator.error("Unexpected '" + prepared.charAt(calculator.position) + "'");
        }
        if (Double.isNaN(value)) throw new IllegalArgumentException("The result is not a number");
        if (Double.isInfinite(value)) throw new IllegalArgumentException("The result is too large or a division by zero");
        return value;
    }

    static String format(double value, int digits) {
        if (value == 0) return "0";
        BigDecimal rounded = new BigDecimal(value).round(new MathContext(digits)).stripTrailingZeros();
        double magnitude = Math.abs(value);
        if (magnitude >= 1e15 || magnitude < 1e-9) {
            return rounded.toString().replace("E+", "e").replace("E", "e");
        }
        return rounded.toPlainString();
    }

    private double expression() {
        enter();
        double value = term();
        while (true) {
            if (take('+')) value += term();
            else if (take('-')) value -= term();
            else break;
        }
        depth--;
        return value;
    }

    private double term() {
        double value = unary();
        while (true) {
            if (take('*')) value *= unary();
            else if (take('/')) {
                double divisor = unary();
                if (divisor == 0) throw new IllegalArgumentException("Division by zero");
                value /= divisor;
            } else if (startsFactor()) value *= unary();
            else break;
        }
        return value;
    }

    private double unary() {
        if (take('-')) {
            enter();
            double value = -unary();
            depth--;
            return value;
        }
        if (take('+')) return unary();
        return power();
    }

    private double power() {
        double base = postfix();
        if (take('^')) {
            enter();
            double exponent = unary();
            depth--;
            return Math.pow(base, exponent);
        }
        return base;
    }

    private double postfix() {
        double value = primary();
        while (true) {
            if (take('%')) value /= 100;
            else if (take('!')) value = factorial(value);
            else return value;
        }
    }

    private double primary() {
        skipSpaces();
        if (take('(')) {
            double value = expression();
            expect(')');
            return value;
        }
        if (position < text.length() && (Character.isDigit(text.charAt(position)) || text.charAt(position) == '.')) {
            return number();
        }
        if (position < text.length() && Character.isLetter(text.charAt(position))) {
            return named();
        }
        throw error(position < text.length() ? "Unexpected '" + text.charAt(position) + "'" : "The expression ends too early");
    }

    private double number() {
        int start = position;
        while (position < text.length() && (Character.isDigit(text.charAt(position)) || text.charAt(position) == '.' || text.charAt(position) == '_')) {
            position++;
        }
        if (position < text.length() && (text.charAt(position) == 'e' || text.charAt(position) == 'E')) {
            int save = position;
            position++;
            if (position < text.length() && (text.charAt(position) == '+' || text.charAt(position) == '-')) position++;
            if (position < text.length() && Character.isDigit(text.charAt(position))) {
                while (position < text.length() && Character.isDigit(text.charAt(position))) position++;
            } else {
                position = save;
            }
        }
        String number = text.substring(start, position).replace("_", "");
        try {
            return Double.parseDouble(number);
        } catch (NumberFormatException e) {
            throw error("Not a number: '" + number + "'");
        }
    }

    private double named() {
        int start = position;
        while (position < text.length() && Character.isLetterOrDigit(text.charAt(position))) position++;
        String name = text.substring(start, position).toLowerCase(Locale.ROOT);
        switch (name) {
            case "pi", "π" -> { return Math.PI; }
            case "e" -> { return Math.E; }
            default -> { }
        }
        skipSpaces();
        if (!take('(')) throw error("Unknown name '" + name + "'. Functions need brackets, e.g. sqrt(2)");
        List<Double> args = new ArrayList<>();
        if (!take(')')) {
            do {
                args.add(expression());
            } while (take(','));
            expect(')');
        }
        return call(name, args);
    }

    private double call(String name, List<Double> args) {
        return switch (name) {
            case "sqrt" -> one(name, args, x -> {
                if (x < 0) throw new IllegalArgumentException("sqrt of a negative number");
                return Math.sqrt(x);
            });
            case "cbrt" -> one(name, args, Math::cbrt);
            case "abs" -> one(name, args, Math::abs);
            case "round" -> args.size() == 2 ? roundTo(args.get(0), args.get(1)) : one(name, args, x -> (double) Math.round(x));
            case "floor" -> one(name, args, Math::floor);
            case "ceil" -> one(name, args, Math::ceil);
            case "sin" -> one(name, args, x -> cleanTrig(Math.sin(Math.toRadians(x))));
            case "cos" -> one(name, args, x -> cleanTrig(Math.cos(Math.toRadians(x))));
            case "tan" -> one(name, args, x -> cleanTrig(Math.tan(Math.toRadians(x))));
            case "ln" -> one(name, args, x -> positive(name, x, Math.log(x)));
            case "log" -> args.size() == 2
                    ? positive(name, args.get(0), Math.log(args.get(0)) / Math.log(args.get(1)))
                    : one(name, args, x -> positive(name, x, Math.log10(x)));
            case "exp" -> one(name, args, Math::exp);
            case "min" -> many(name, args).stream().mapToDouble(Double::doubleValue).min().orElseThrow();
            case "max" -> many(name, args).stream().mapToDouble(Double::doubleValue).max().orElseThrow();
            case "mod" -> two(name, args, (a, b) -> {
                if (b == 0) throw new IllegalArgumentException("Division by zero");
                return a % b;
            });
            case "pow" -> two(name, args, Math::pow);
            default -> throw new IllegalArgumentException("Unknown function '" + name
                    + "'. Known: sqrt cbrt abs round floor ceil sin cos tan ln log exp min max mod pow");
        };
    }

    private static double one(String name, List<Double> args, Function<Double, Double> function) {
        if (args.size() != 1) throw new IllegalArgumentException(name + " takes one number");
        return function.apply(args.get(0));
    }

    private interface Binary {
        double apply(double a, double b);
    }

    private static double two(String name, List<Double> args, Binary function) {
        if (args.size() != 2) throw new IllegalArgumentException(name + " takes two numbers");
        return function.apply(args.get(0), args.get(1));
    }

    private static List<Double> many(String name, List<Double> args) {
        if (args.isEmpty()) throw new IllegalArgumentException(name + " needs at least one number");
        return args;
    }

    private static double roundTo(double value, double places) {
        if (places != Math.rint(places) || places < 0 || places > 15) {
            throw new IllegalArgumentException("round(x, places) needs 0 to 15 places");
        }
        return new BigDecimal(value).setScale((int) places, java.math.RoundingMode.HALF_UP).doubleValue();
    }

    private static double positive(String name, double x, double result) {
        if (x <= 0) throw new IllegalArgumentException(name + " needs a number above 0");
        return result;
    }

    private static double cleanTrig(double value) {
        return Math.abs(value) < 1e-12 ? 0 : value;
    }

    private static double factorial(double value) {
        if (value < 0 || value != Math.rint(value)) throw new IllegalArgumentException("! needs a whole number 0 or above");
        if (value > 170) throw new IllegalArgumentException("The result is too large");
        double result = 1;
        for (int i = 2; i <= value; i++) result *= i;
        return result;
    }

    private boolean startsFactor() {
        skipSpaces();
        if (position >= text.length()) return false;
        char next = text.charAt(position);
        return next == '(' || Character.isLetter(next);
    }

    private void enter() {
        if (++depth > MAX_DEPTH) throw new IllegalArgumentException("The expression is nested too deeply");
    }

    private boolean take(char expected) {
        skipSpaces();
        if (position < text.length() && text.charAt(position) == expected) {
            position++;
            return true;
        }
        return false;
    }

    private void expect(char expected) {
        if (!take(expected)) throw error("Expected '" + expected + "'");
    }

    private void skipSpaces() {
        while (position < text.length() && Character.isWhitespace(text.charAt(position))) position++;
    }

    private IllegalArgumentException error(String message) {
        return new IllegalArgumentException(message + " at position " + (position + 1) + " in '" + text + "'");
    }
}
