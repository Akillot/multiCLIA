package core.external;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.IOException;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Timeout(60)
class McpClientTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(20);

    @Test
    void collectsToolsFromAllPagesAndIgnoresNoise() throws Exception {
        try (McpClient client = start(TIMEOUT)) {
            List<String> names = client.listTools().stream().map(McpClient.Tool::name).toList();
            assertEquals(List.of("echo", "fail", "die", "env", "bad name", "ECHO"), names);
        }
    }

    @Test
    void crashOnStartShowsWhatTheAppPrinted() {
        IOException ex = assertThrows(IOException.class, () -> start(TIMEOUT, "crash"));
        assertTrue(ex.getMessage().contains("boom: config not found"), ex.getMessage());
    }

    @Test
    void silentAppTimesOut() {
        IOException ex = assertThrows(IOException.class, () -> start(Duration.ofSeconds(2), "silent"));
        assertTrue(ex.getMessage().contains("did not answer 'initialize'"), ex.getMessage());
    }

    @Test
    void closeStopsTheProcess() throws Exception {
        McpClient client = start(TIMEOUT);
        assertTrue(client.isAlive());

        client.close();

        assertFalse(client.isAlive());
        assertThrows(IOException.class, client::listTools);
    }

    private static McpClient start(Duration timeout, String... modes) throws Exception {
        return McpClient.start(new ProcessBuilder(FakeMcpServer.command(modes)), timeout);
    }
}
