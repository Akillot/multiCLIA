package core.app;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParamTest {

    @Test
    void rejectsBlankName() {
        assertThrows(IllegalArgumentException.class, () -> Param.required(" ", "abcd"));
    }

    @Test
    void rejectsEmptyName() {
        assertThrows(IllegalArgumentException.class, () -> Param.optional("", "abcd"));
    }

    @Test
    void rejectsNullNameWithClearError() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> Param.required(null, "abcd"));
        assertTrue(ex.getMessage().contains("'null'"));
    }

    @Test
    void errorShowsBlankNameInQuotes() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> Param.required("  ", "abcd"));
        assertTrue(ex.getMessage().contains("'  '"));
    }

    @Test
    void requiredCreatesRequiredParam() {
        Param param = Param.required("city", "City name");
        assertEquals("city", param.name());
        assertEquals("City name", param.description());
        assertTrue(param.isRequired());
    }

    @Test
    void optionalCreatesOptionalParam() {
        Param param = Param.optional("zone", "Time zone");
        assertEquals("zone", param.name());
        assertEquals("Time zone", param.description());
        assertFalse(param.isRequired());
    }
}
