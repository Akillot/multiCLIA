package tools.qr;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QrTextTest {

    @Test
    void drawsTwoRowsPerLineWithAQuietBorder() throws Exception {
        List<String> lines = QrCodeGenerator.textQr("https://example.com").lines().toList();
        int width = lines.get(0).length();

        assertTrue(lines.stream().allMatch(line -> line.length() == width), lines.toString());
        assertEquals((width + 1) / 2, lines.size());
        assertTrue(lines.stream().allMatch(line -> line.charAt(0) == '█' || line.charAt(0) == '▀'), "left border is light");
        assertTrue(lines.get(0).chars().allMatch(c -> c == '█' || c == '▀'), "top border is light");
    }

    @Test
    void emptyTextIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> QrCodeGenerator.textQr(" "));
    }
}
