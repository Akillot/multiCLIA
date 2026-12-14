package core.app;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ActionTest {

    private static final Args NO_ARGS = new Args(Map.of());

    @Test
    void runPassesArgsToHandlerAndReturnsItsResult() throws Exception {
        Action hello = new Action("hello", "Says hello", List.of(), args -> "Hello, " + args.require("name"));

        String result = hello.run(new Args(Map.of("name", "Nick")));

        assertEquals("Hello, Nick", result);
    }

    @Test
    void runLetsHandlerExceptionThrough() {
        IOException failure = new IOException("no network");
        Action broken = new Action("broken", "Always fails", List.of(), args -> {
            throw failure;
        });

        assertSame(failure, assertThrows(IOException.class, () -> broken.run(NO_ARGS)));
    }

    @Test
    void rejectsBlankName() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> new Action("  ", "abcd", List.of(), args -> "ok"));
        assertTrue(ex.getMessage().contains("Action name"));
        assertTrue(ex.getMessage().contains("'  '"));
    }

    @Test
    void rejectsNullNameWithClearError() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> new Action(null, "abcd", List.of(), args -> "ok"));
        assertTrue(ex.getMessage().contains("'null'"));
    }

    @Test
    void rejectsMissingHandlerOnCreationAndNamesTheAction() {
        NullPointerException ex = assertThrows(NullPointerException.class,
                () -> new Action("get", "abcd", List.of(), null));
        assertTrue(ex.getMessage().contains("'get'"));
    }

    @Test
    void laterChangesToSourceListDoNotAffectParams() {
        Param city = Param.required("city", "City name");
        List<Param> source = new ArrayList<>(List.of(city));
        Action action = new Action("get", "abcd", source, args -> "ok");

        source.clear();

        assertEquals(List.of(city), action.params());
    }
}
