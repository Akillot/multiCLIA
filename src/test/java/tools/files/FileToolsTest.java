package tools.files;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FileToolsTest {

    @TempDir
    Path dir;

    private Path file(String name, String text) throws IOException {
        Path path = dir.resolve(name);
        Files.createDirectories(path.getParent());
        Files.writeString(path, text, StandardCharsets.UTF_8);
        return path;
    }

    @Test
    void listShowsFoldersFirstWithSizes() throws Exception {
        file("b.txt", "12345");
        file("A.txt", "1");
        Files.createDirectories(dir.resolve("zeta"));

        String text = FileTools.list(dir);

        assertEquals(dir + " (3 items):\n  zeta/\n  A.txt  1 B\n  b.txt  5 B", text);
    }

    @Test
    void listOfAnEmptyOrMissingFolder() throws Exception {
        assertEquals(dir + " is empty", FileTools.list(dir));
        assertThrows(IOException.class, () -> FileTools.list(dir.resolve("nope")));
        file("f.txt", "x");
        IOException error = assertThrows(IOException.class, () -> FileTools.list(dir.resolve("f.txt")));
        assertTrue(error.getMessage().contains("is a file"), error.getMessage());
    }

    @Test
    void findMatchesGlobsAndPlainWordsIgnoringCase() throws Exception {
        file("docs/Report-2026.PDF", "x");
        file("docs/notes.md", "x");
        file(".git/report.pdf", "x");

        assertEquals("Files matching '*.pdf' in " + dir + ":\n  " + Path.of("docs", "Report-2026.PDF"), FileTools.find("*.pdf", dir));
        assertTrue(FileTools.find("report", dir).contains("Report-2026.PDF"));
        assertFalse(FileTools.find("report", dir).contains(".git"));
        assertEquals("No files matching 'zzz' in " + dir, FileTools.find("zzz", dir));
    }

    @Test
    void findStopsAtTheLimit() throws Exception {
        for (int i = 0; i < FileTools.MAX_FOUND + 5; i++) file("f" + i + ".txt", "");

        String text = FileTools.find("*.txt", dir);

        assertEquals(FileTools.MAX_FOUND + 2, text.lines().count());
        assertTrue(text.endsWith("stopped at " + FileTools.MAX_FOUND + " files, narrow the pattern"), text);
    }

    @Test
    void largestSortsFromTheBiggest() throws Exception {
        file("small.txt", "1");
        file("sub/big.txt", "1".repeat(3000));
        file("mid.txt", "1".repeat(20));

        String text = FileTools.largest(dir);

        assertEquals("Largest files in " + dir + ":\n" + "     2.9 KB  " + Path.of("sub", "big.txt") + "\n"
                + "       20 B  mid.txt\n" + "        1 B  small.txt", text);
    }

    @Test
    void readGivesTextAndRefusesBinaryFiles() throws Exception {
        assertEquals("привет\nмир", FileTools.read(file("ru.txt", "привет\nмир\n\n")));

        Path binary = dir.resolve("x.bin");
        Files.write(binary, new byte[]{1, 2, 0, 3});
        assertEquals("x.bin is not a text file", assertThrows(IOException.class, () -> FileTools.read(binary)).getMessage());
        assertTrue(FileTools.isBinary(new byte[]{(byte) 0xC3, (byte) 0x28}));
        assertFalse(FileTools.isBinary("ок".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void readCutsLongFilesAndExplainsMistakes() throws Exception {
        String text = FileTools.read(file("long.txt", "a".repeat(FileTools.MAX_TEXT + 10)));

        assertTrue(text.startsWith("a".repeat(FileTools.MAX_TEXT) + "\n… (cut, the file has"), text.substring(FileTools.MAX_TEXT));
        assertEquals("No file " + dir.resolve("none.txt"), assertThrows(IOException.class, () -> FileTools.read(dir.resolve("none.txt"))).getMessage());
        assertTrue(assertThrows(IOException.class, () -> FileTools.read(dir)).getMessage().contains("is a folder"));
    }

    @Test
    void writeCreatesOnlyNewFiles() throws Exception {
        Path target = dir.resolve("new.txt");

        assertEquals("Saved " + target + " (6 B)", FileTools.write(target, "hello"));
        assertEquals("hello\n", Files.readString(target));
        IOException error = assertThrows(IOException.class, () -> FileTools.write(target, "again"));
        assertTrue(error.getMessage().endsWith("already exists. Use files.append to add to it"), error.getMessage());
        assertEquals("hello\n", Files.readString(target));
        assertThrows(IOException.class, () -> FileTools.write(dir.resolve("no/such/folder.txt"), "x"));
    }

    @Test
    void appendAddsLinesAndCreatesTheFile() throws Exception {
        Path target = file("log.txt", "first");

        FileTools.append(target, "second");
        String created = FileTools.append(dir.resolve("fresh.txt"), "one");

        assertEquals("first\nsecond\n", Files.readString(target));
        assertTrue(created.startsWith("Created "), created);
    }

    @Test
    void humanSizes() {
        assertEquals("0 B", FileTools.human(0));
        assertEquals("1023 B", FileTools.human(1023));
        assertEquals("1.0 KB", FileTools.human(1024));
        assertEquals("15 MB", FileTools.human(15L * 1024 * 1024));
        assertEquals("2.0 TB", FileTools.human(2L << 40));
    }

    @Test
    void resolveExpandsHome() {
        assertEquals(Path.of(System.getProperty("user.home"), "docs"), FileTools.resolve("~/docs"));
        assertEquals(Path.of("").toAbsolutePath(), FileTools.resolve(""));
    }
}
