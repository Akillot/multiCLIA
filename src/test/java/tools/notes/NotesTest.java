package tools.notes;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NotesTest {

    @TempDir
    Path home;

    private Notes notes() {
        return new Notes(home.resolve(Notes.FILE_NAME), () -> LocalDateTime.of(2026, 12, 16, 9, 5));
    }

    @Test
    void addAndListKeepTheOrder() throws Exception {
        Notes notes = notes();

        assertEquals("Saved note 1", notes.add("  купить хлеб "));
        assertEquals("Saved note 2", notes.add("погода:\n+3 °C"));

        assertEquals("1. 2026-12-16 09:05  купить хлеб\n2. 2026-12-16 09:05  погода:\n   +3 °C", notes().list());
    }

    @Test
    void searchIgnoresCaseAndKeepsNumbers() throws Exception {
        Notes notes = notes();
        notes.add("one");
        notes.add("Купить ХЛЕБ");

        assertEquals("2. 2026-12-16 09:05  Купить ХЛЕБ", notes.search("хлеб"));
        assertEquals("No notes with 'milk'", notes.search(" milk "));
    }

    @Test
    void removeByNumber() throws Exception {
        Notes notes = notes();
        notes.add("first");
        notes.add("second");

        assertEquals("Removed note 1: first", notes.remove(1));
        assertEquals("1. 2026-12-16 09:05  second", notes.list());
        assertEquals("No note 3, there are notes 1 to 1",
                assertThrows(IllegalArgumentException.class, () -> notes.remove(3)).getMessage());
        assertThrows(IllegalArgumentException.class, () -> notes.remove(0));
    }

    @Test
    void emptyStatesAndMistakes() throws Exception {
        Notes notes = notes();

        assertEquals("No notes yet. Add one with notes.add <text>", notes.list());
        assertEquals("There are no notes", assertThrows(IllegalArgumentException.class, () -> notes.remove(1)).getMessage());
        assertThrows(IllegalArgumentException.class, () -> notes.add("   "));

        Files.writeString(home.resolve(Notes.FILE_NAME), "{broken");
        IOException error = assertThrows(IOException.class, notes::list);
        assertTrue(error.getMessage().contains("is not valid JSON"), error.getMessage());
    }
}
