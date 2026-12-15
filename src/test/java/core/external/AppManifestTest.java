package core.external;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppManifestTest {

    @Test
    void readsAllFields() throws IOException {
        AppManifest manifest = AppManifest.parse("""
                {"id":"dice","name":"Dice","version":"1.0.0","description":"Roll dice",
                 "command":["python3","server.py"]}""");

        assertEquals(new AppManifest("dice", "Dice", "1.0.0", "Roll dice",
                List.of("python3", "server.py")), manifest);
    }

    @Test
    void windowsUsesItsOwnCommandWhenGiven() throws IOException {
        String json = "{\"id\":\"dice\",\"command\":[\"python3\",\"server.py\"],"
                + "\"windowsCommand\":[\"python\",\"server.py\"]}";

        assertEquals(List.of("python", "server.py"), AppManifest.parse(json, true).command());
        assertEquals(List.of("python3", "server.py"), AppManifest.parse(json, false).command());
    }

    @Test
    void windowsFallsBackToCommand() throws IOException {
        String json = "{\"id\":\"dice\",\"command\":[\"node\",\"server.js\"]}";

        assertEquals(List.of("node", "server.js"), AppManifest.parse(json, true).command());
    }

    @Test
    void brokenWindowsCommandIsNamed() {
        IOException e = assertThrows(IOException.class, () -> AppManifest.parse(
                "{\"id\":\"dice\",\"command\":[\"x\"],\"windowsCommand\":\"py\"}", true));

        assertTrue(e.getMessage().contains("'windowsCommand'"), e.getMessage());
    }

    @Test
    void onlyIdAndCommandAreRequired() throws IOException {
        AppManifest manifest = AppManifest.parse("{\"id\":\"dice\",\"command\":[\"./run\"]}");

        assertEquals(new AppManifest("dice", "dice", "0.0.0", "", List.of("./run")), manifest);
    }

    @Test
    void namesTheBrokenField() {
        assertTrue(errorOf("{\"command\":[\"x\"]}").contains("'id'"));
        assertTrue(errorOf("{\"id\":\"dice\"}").contains("'command'"));
        assertTrue(errorOf("{\"id\":\"dice\",\"command\":\"python3\"}").contains("'command'"));
        assertTrue(errorOf("{oops").contains("not valid JSON"));
        assertTrue(errorOf("[]").contains("JSON object"));
    }

    @Test
    void rejectsIdsThatCouldEscapeTheFolderOrCannotBeTyped() {
        for (String id : List.of("../evil", "my.app", "My", "a b", "", "a/b")) {
            assertTrue(errorOf("{\"id\":\"" + id + "\",\"command\":[\"x\"]}").contains("id '" + id + "'"), id);
        }
    }

    @Test
    void rejectsControlCharactersInCommand() {
        assertTrue(errorOf("{\"id\":\"dice\",\"command\":[\"rm\\u001b[2K\"]}").contains("control characters"));
    }

    @Test
    void removesTerminalCodesFromDisplayedText() throws IOException {
        AppManifest manifest = AppManifest.parse(
                "{\"id\":\"dice\",\"name\":\"\\u001b[31mDice\\nAllow? y\",\"command\":[\"x\"]}");

        assertEquals("Dice Allow? y", manifest.name());
    }

    @Test
    void idMustMatchFolderName(@TempDir Path dir) throws IOException {
        Path folder = Files.createDirectory(dir.resolve("other"));
        Files.writeString(folder.resolve(AppManifest.FILE_NAME), "{\"id\":\"dice\",\"command\":[\"x\"]}");

        assertTrue(assertThrows(IOException.class, () -> AppManifest.load(folder)).getMessage().contains("'other'"));
    }

    private static String errorOf(String json) {
        return assertThrows(IOException.class, () -> AppManifest.parse(json)).getMessage();
    }
}
