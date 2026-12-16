package core;

import org.junit.jupiter.api.Test;

import java.net.URISyntaxException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProcessTextTest {

    public static void main(String[] args) throws Exception {
        switch (args[0]) {
            case "hello" -> {
                System.out.println("hello");
                System.err.println("from stderr");
            }
            case "fail" -> System.exit(4);
            case "long" -> System.out.print("x".repeat(ProcessText.MAX_LENGTH + 100));
            case "slow" -> Thread.sleep(60_000);
            case "echo" -> {
                System.out.write(System.in.readAllBytes());
                System.out.flush();
                System.err.print(System.getenv("MULTICLIA_TEST"));
            }
            default -> throw new IllegalArgumentException(args[0]);
        }
    }

    private static List<String> self(String mode) throws URISyntaxException {
        String classPath = Path.of(ProcessTextTest.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
        String mainClasses = Path.of(ProcessText.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
        return List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp", classPath + java.io.File.pathSeparator + mainClasses, ProcessTextTest.class.getName(), mode);
    }

    @Test
    void collectsStdoutAndStderr() throws Exception {
        String text = ProcessText.run(self("hello"), Duration.ofSeconds(20));

        assertTrue(text.contains("hello"), text);
        assertTrue(text.contains("from stderr"), text);
    }

    @Test
    void reportsANonZeroExitCode() throws Exception {
        assertTrue(ProcessText.run(self("fail"), Duration.ofSeconds(20)).endsWith("(exit code 4)"));
    }

    @Test
    void cutsVeryLongOutput() throws Exception {
        String text = ProcessText.run(self("long"), Duration.ofSeconds(20));

        assertTrue(text.length() < ProcessText.MAX_LENGTH + 100, "length " + text.length());
        assertTrue(text.contains("(cut, " + (ProcessText.MAX_LENGTH + 100) + " characters in all)"), text.substring(text.length() - 60));
    }

    @Test
    void stopsAProgramThatRunsTooLong() throws Exception {
        long start = System.nanoTime();

        String text = ProcessText.run(self("slow"), Duration.ofSeconds(2));

        assertTrue(text.endsWith("(stopped after 2 s)"), text);
        assertTrue(Duration.ofNanos(System.nanoTime() - start).toSeconds() < 15);
    }

    @Test
    void missingProgramIsAClearError() {
        Exception error = assertThrows(java.io.IOException.class,
                () -> ProcessText.run(List.of("no-such-program-multiclia"), Duration.ofSeconds(5)));
        assertTrue(error.getMessage().contains("no-such-program-multiclia"));
    }

    @Test
    void hostsCannotLookLikeOptions() {
        assertEquals("example.com", ProcessText.requireHost("example.com"));
        assertEquals("::1", ProcessText.requireHost("::1") );
        for (String bad : new String[]{"-f", "--help", "a b", "host;rm", "", "a&b"}) {
            assertThrows(IllegalArgumentException.class, () -> ProcessText.requireHost(bad), bad);
        }
    }

    @Test
    void captureSendsInputAndKeepsStreamsApart() throws Exception {
        ProcessText.Captured result = ProcessText.capture(self("echo"), "привет".getBytes(java.nio.charset.StandardCharsets.UTF_8),
                java.util.Map.of("MULTICLIA_TEST", "env ok"), Duration.ofSeconds(20));

        assertEquals(0, result.exitCode());
        assertEquals("привет", new String(result.output(), java.nio.charset.StandardCharsets.UTF_8));
        assertEquals("env ok", result.errors());
    }

    @Test
    void captureGivesTheExitCodeAndStopsSlowPrograms() throws Exception {
        assertEquals(4, ProcessText.capture(self("fail"), null, java.util.Map.of(), Duration.ofSeconds(20)).exitCode());

        java.io.IOException error = assertThrows(java.io.IOException.class,
                () -> ProcessText.capture(self("slow"), null, java.util.Map.of(), Duration.ofSeconds(1)));
        assertTrue(error.getMessage().contains("did not finish in 1 s"), error.getMessage());
    }
}
