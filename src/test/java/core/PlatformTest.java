package core;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlatformTest {

    @Test
    void recognisesWindowsByName() {
        assertTrue(Platform.isWindows("Windows 11"));
        assertTrue(Platform.isWindows("windows server 2022"));
        assertFalse(Platform.isWindows("Mac OS X"));
        assertFalse(Platform.isWindows("Linux"));
        assertFalse(Platform.isWindows(""));
    }

    @Test
    void pingStopsAfterFourPacketsEverywhere() {
        assertEquals(List.of("ping", "-n", "4", "example.com"), Platform.ping("example.com", true));
        assertEquals(List.of("ping", "-c", "4", "example.com"), Platform.ping("example.com", false));
    }

    @Test
    void traceRouteHasDifferentNames() {
        assertEquals(List.of("tracert", "example.com"), Platform.traceRoute("example.com", true));
        assertEquals(List.of("traceroute", "example.com"), Platform.traceRoute("example.com", false));
    }

    @Test
    void hostStaysOneArgument() {
        assertEquals("a & del x", Platform.ping("a & del x", true).get(3));
    }

    @Test
    void windowsShellCommandsGoThroughCmd() {
        assertEquals(List.of("cmd", "/c", "dir", "/b"), Platform.shell(List.of("dir", "/b"), true));
        assertEquals(List.of("ls", "-la"), Platform.shell(List.of("ls", "-la"), false));
    }

    @Test
    void bareProgramsOnWindowsStartThroughCmd() {
        assertEquals(List.of("cmd", "/c", "npx", "-y", "server"), Platform.launch(List.of("npx", "-y", "server"), true));
        assertEquals(List.of("npx", "-y", "server"), Platform.launch(List.of("npx", "-y", "server"), false));
    }

    @Test
    void programsWithPathOrExtensionStartDirectly() {
        assertEquals(List.of("C:\\Program Files\\Java\\bin\\java", "-jar", "x.jar"),
                Platform.launch(List.of("C:\\Program Files\\Java\\bin\\java", "-jar", "x.jar"), true));
        assertEquals(List.of("node.exe", "server.js"), Platform.launch(List.of("node.exe", "server.js"), true));
        assertEquals(List.of("./run", "x"), Platform.launch(List.of("./run", "x"), true));
    }
}
