package tools.network;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NetworkInfoTest {

    @Test
    void macIsWrittenWithDashes() {
        assertEquals("00-1A-FF", NetworkInfo.mac(new byte[]{0, 0x1A, (byte) 0xFF}));
    }

    @Test
    void onlyWebAddressesAreAccepted() {
        assertEquals("example.com", NetworkInfo.requireWebAddress("https://example.com/a").getHost());
        for (String bad : new String[]{"file:///etc/passwd", "example.com", "ftp://example.com", "http://", "not a url"}) {
            assertThrows(IllegalArgumentException.class, () -> NetworkInfo.requireWebAddress(bad), bad);
        }
    }

    @Test
    void longBodiesAreCut() {
        String text = NetworkInfo.describeResponse(200, "OK", 12, "text/plain", "y".repeat(NetworkInfo.MAX_BODY + 5));

        assertTrue(text.startsWith("HTTP 200 OK in 12 ms, text/plain\n\n"), text.substring(0, 40));
        assertTrue(text.endsWith("(cut, " + (NetworkInfo.MAX_BODY + 5) + " characters in all)"));
    }

    @Test
    void getShowsStatusAndBodyOfALocalServer() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/hi", exchange -> {
            byte[] body = "привет".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "text/plain; charset=utf-8");
            exchange.sendResponseHeaders(404, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        try {
            String text = NetworkInfo.get("http://127.0.0.1:" + server.getAddress().getPort() + "/hi");

            assertTrue(text.startsWith("HTTP 404"), text);
            assertTrue(text.endsWith("\n\nпривет"), text);
        } finally {
            server.stop(0);
        }
    }

    @Test
    void interfacesIncludeLoopback() throws Exception {
        assertTrue(NetworkInfo.interfaces().contains("(loopback)"));
    }
}
