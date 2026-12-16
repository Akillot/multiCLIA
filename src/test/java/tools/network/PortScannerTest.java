package tools.network;

import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PortScannerTest {

    private static final InetAddress LOOPBACK = InetAddress.getLoopbackAddress();

    @Test
    void findsListeningPortsInOrder() throws Exception {
        try (ServerSocket first = new ServerSocket(0, 1, LOOPBACK);
             ServerSocket second = new ServerSocket(0, 1, LOOPBACK)) {
            int low = Math.min(first.getLocalPort(), second.getLocalPort());
            int high = Math.max(first.getLocalPort(), second.getLocalPort());

            List<Integer> found = PortScanner.scan(LOOPBACK, low, high).stream()
                    .map(PortScanner.OpenPort::port).toList();

            assertEquals(low, found.get(0));
            assertEquals(high, found.get(found.size() - 1));
            assertTrue(found.stream().sorted().toList().equals(found));
        }
    }

    @Test
    void closedPortIsNotReported() throws Exception {
        int port;
        try (ServerSocket socket = new ServerSocket(0, 1, LOOPBACK)) {
            port = socket.getLocalPort();
        }

        assertFalse(PortScanner.scan(LOOPBACK, port, port).stream().anyMatch(open -> open.port() == port));
    }

    @Test
    void wrongRangesAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> PortScanner.scan(LOOPBACK, 0, 10));
        assertThrows(IllegalArgumentException.class, () -> PortScanner.scan(LOOPBACK, 10, 70_000));
        assertThrows(IllegalArgumentException.class, () -> PortScanner.scan(LOOPBACK, 20, 10));
    }

    @Test
    void describeNamesKnownServices() {
        assertEquals("22 SSH\n54321 Unknown", PortScanner.describe(List.of(
                new PortScanner.OpenPort(22, PortScanner.serviceOf(22)),
                new PortScanner.OpenPort(54321, PortScanner.serviceOf(54321)))));
        assertEquals("No open TCP ports on this computer", PortScanner.describe(List.of()));
    }
}
