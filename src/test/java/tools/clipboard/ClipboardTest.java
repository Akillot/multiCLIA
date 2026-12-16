package tools.clipboard;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClipboardTest {

    @Test
    void eachSystemHasItsCommands() {
        assertEquals(List.of("pbcopy"), Clipboard.copyCommand(Clipboard.System.MAC));
        assertEquals(List.of("pbpaste"), Clipboard.pasteCommand(Clipboard.System.MAC));
        assertEquals(List.of("wl-copy"), Clipboard.copyCommand(Clipboard.System.WAYLAND));
        assertEquals(List.of("xclip", "-selection", "clipboard", "-out"), Clipboard.pasteCommand(Clipboard.System.X11));
        assertEquals("powershell", Clipboard.copyCommand(Clipboard.System.WINDOWS).get(0));
        assertTrue(Clipboard.copyCommand(Clipboard.System.WINDOWS).get(4).contains("FromBase64String"));
    }

    @Test
    void windowsTextTravelsAsBase64() {
        String text = "привет 🙂\r\nline";
        byte[] output = (Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8)) + "\r\n").getBytes(StandardCharsets.US_ASCII);

        assertEquals(text, Clipboard.decode(Clipboard.System.WINDOWS, output));
        assertEquals("", Clipboard.decode(Clipboard.System.WINDOWS, new byte[0]));
        assertEquals("ок", Clipboard.decode(Clipboard.System.MAC, "ок".getBytes(StandardCharsets.UTF_8)));
    }
}
