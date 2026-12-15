package core.ui;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NavigationTest {

    private final List<String> drawn = new ArrayList<>();
    private final Navigation navigation = new Navigation(() -> drawn.add("menu"));
    private final Runnable help = () -> drawn.add("help");

    @Test
    void backFromPageOpenedInMenuDrawsMenu() {
        navigation.back();

        assertEquals(List.of("menu"), drawn);
    }

    @Test
    void backReturnsToPreviousPageAndThenToMenu() {
        navigation.enter(help);
        navigation.back();
        assertTrue(navigation.isInside(help));

        navigation.leave(help);

        assertFalse(navigation.isInside(help));
        assertEquals(List.of("help", "help", "menu"), drawn);
    }

    @Test
    void homeSkipsPreviousPages() {
        navigation.enter(help);
        navigation.home();

        assertFalse(navigation.isInside(help));
        assertEquals(List.of("help", "menu"), drawn);
    }
}
