package core.app;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandTest {

    @Test
    void runsItsStep() {
        AtomicInteger runs = new AtomicInteger();
        Command command = Command.of("timer", "Count down", runs::incrementAndGet);

        boolean redraw = command.run();

        assertEquals(1, runs.get());
        assertFalse(redraw);
    }

    @Test
    void stepCanAskToRedrawTheScreen() {
        assertTrue(new Command("ask", "Chat", () -> true).run());
    }

    @Test
    void nameMustBeOneWordWithoutDots() {
        assertThrows(IllegalArgumentException.class, () -> Command.of("current time", "x", () -> {}));
        assertThrows(IllegalArgumentException.class, () -> Command.of("time.now", "x", () -> {}));
        assertThrows(IllegalArgumentException.class, () -> Command.of(" ", "x", () -> {}));
        assertThrows(IllegalArgumentException.class, () -> Command.of(null, "x", () -> {}));
    }

    @Test
    void stepIsRequired() {
        assertThrows(NullPointerException.class, () -> Command.of("timer", "x", null));
    }
}
