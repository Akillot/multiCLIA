package core;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

public final class ProcessText {

    public static final int MAX_LENGTH = 20_000;
    private static final Pattern HOST = Pattern.compile("[A-Za-z0-9:][A-Za-z0-9.:_-]*");

    private ProcessText() {}

    public record Captured(int exitCode, byte[] output, String errors) {}

    public static Captured capture(List<String> command, byte[] input, Map<String, String> environment, Duration timeout)
            throws IOException, InterruptedException {
        Process process;
        try {
            ProcessBuilder builder = new ProcessBuilder(command);
            builder.environment().putAll(environment);
            process = builder.start();
        } catch (IOException e) {
            throw new IOException("Cannot start '" + command.get(0) + "'. Is it installed?", e);
        }
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ByteArrayOutputStream errors = new ByteArrayOutputStream();
        Thread outReader = new Thread(() -> copy(process.getInputStream(), output), "process-out");
        Thread errReader = new Thread(() -> copy(process.getErrorStream(), errors), "process-err");
        outReader.setDaemon(true);
        errReader.setDaemon(true);
        outReader.start();
        errReader.start();
        try (var stdin = process.getOutputStream()) {
            if (input != null) stdin.write(input);
        } catch (IOException ignored) {
        }
        if (!process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
            process.descendants().forEach(ProcessHandle::destroyForcibly);
            process.destroyForcibly();
            throw new IOException("'" + command.get(0) + "' did not finish in " + timeout.toSeconds() + " s");
        }
        outReader.join(2_000);
        errReader.join(2_000);
        synchronized (output) {
            synchronized (errors) {
                return new Captured(process.exitValue(), output.toByteArray(), errors.toString(nativeCharset()).strip());
            }
        }
    }

    public static String run(List<String> command, Duration timeout) throws IOException, InterruptedException {
        Process process;
        try {
            process = new ProcessBuilder(command).redirectErrorStream(true).start();
        } catch (IOException e) {
            throw new IOException("Cannot start '" + command.get(0) + "'. Is it installed?", e);
        }
        process.getOutputStream().close();

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        Thread reader = new Thread(() -> copy(process.getInputStream(), bytes), "process-text");
        reader.setDaemon(true);
        reader.start();

        boolean finished = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
        if (!finished) {
            process.descendants().forEach(ProcessHandle::destroyForcibly);
            process.destroyForcibly();
        }
        reader.join(2_000);

        String text;
        synchronized (bytes) {
            text = bytes.toString(nativeCharset()).strip();
        }
        if (text.length() > MAX_LENGTH) text = text.substring(0, MAX_LENGTH) + "\n… (cut, " + text.length() + " characters in all)";
        if (!finished) text += "\n(stopped after " + timeout.toSeconds() + " s)";
        else if (process.exitValue() != 0) text += "\n(exit code " + process.exitValue() + ")";
        return text;
    }

    public static String requireHost(String host) {
        if (host == null || !HOST.matcher(host).matches()) {
            throw new IllegalArgumentException("Not a host name or address: '" + host + "'");
        }
        return host;
    }

    private static void copy(InputStream in, ByteArrayOutputStream out) {
        byte[] buffer = new byte[8192];
        try (in) {
            int read;
            while ((read = in.read(buffer)) != -1) {
                synchronized (out) {
                    out.write(buffer, 0, read);
                }
            }
        } catch (IOException ignored) {
        }
    }

    private static Charset nativeCharset() {
        String name = System.getProperty("native.encoding");
        try {
            return name == null ? Charset.defaultCharset() : Charset.forName(name);
        } catch (RuntimeException e) {
            return Charset.defaultCharset();
        }
    }
}
