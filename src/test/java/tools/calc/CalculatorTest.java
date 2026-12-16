package tools.calc;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CalculatorTest {

    private static String calc(String expression) {
        return Calculator.format(Calculator.evaluate(expression), 12);
    }

    @Test
    void precedenceAndBrackets() {
        assertEquals("14", calc("2 + 3 * 4"));
        assertEquals("80", calc("(2+3)*4^2"));
        assertEquals("512", calc("2^3^2"));
        assertEquals("-4", calc("-2^2"));
        assertEquals("4", calc("(-2)^2"));
        assertEquals("2.5", calc("10 / 4"));
        assertEquals("1", calc("10 - 4 - 5"));
    }

    @Test
    void percentFactorialAndImplicitMultiplication() {
        assertEquals("12", calc("15% * 80"));
        assertEquals("351", calc("15% of 2340"));
        assertEquals("120", calc("5!"));
        assertEquals("6.28318530718", calc("2pi"));
        assertEquals("10", calc("2(3+2)"));
        assertEquals("6", calc("2 × 3"));
        assertEquals("1000000", calc("1_000_000"));
        assertEquals("1500", calc("1.5e3"));
    }

    @Test
    void functions() {
        assertEquals("1.41421356237", calc("sqrt(2)"));
        assertEquals("0.5", calc("sin(30)"));
        assertEquals("0", calc("cos(90)"));
        assertEquals("3", calc("log(1000)"));
        assertEquals("3", calc("log(8, 2)"));
        assertEquals("1", calc("ln(e)"));
        assertEquals("3.14", calc("round(pi, 2)"));
        assertEquals("7", calc("max(1, 7, 3)"));
        assertEquals("1", calc("mod(10, 3)"));
    }

    @Test
    void floatingNoiseIsHidden() {
        assertEquals("0.3", calc("0.1 + 0.2"));
        assertEquals("1e20", calc("10^20"));
        assertEquals("0", calc("0"));
    }

    @Test
    void mistakesAreExplained() {
        assertEquals("Division by zero", assertThrows(IllegalArgumentException.class, () -> calc("1/0")).getMessage());
        assertTrue(assertThrows(IllegalArgumentException.class, () -> calc("2 +")).getMessage().startsWith("The expression ends too early"));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> calc("foo(1)")).getMessage().startsWith("Unknown function 'foo'"));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> calc("x")).getMessage().startsWith("Unknown name 'x'"));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> calc("(1")).getMessage().startsWith("Expected ')'"));
        assertThrows(IllegalArgumentException.class, () -> calc("sqrt(-1)"));
        assertThrows(IllegalArgumentException.class, () -> calc("171!"));
        assertThrows(IllegalArgumentException.class, () -> calc(""));
        assertThrows(IllegalArgumentException.class, () -> calc("(".repeat(200) + "1" + ")".repeat(200)));
    }
}
