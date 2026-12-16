package tools.ai;

import core.Platform;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

public final class CommandModel implements ChatModel {

    private static final int MAX_ERROR_LENGTH = 500;

    private final String name;
    private final List<String> command;
    private final Duration timeout;

    public CommandModel(String name, List<String> command, Duration timeout) {
        if (command.isEmpty()) throw new IllegalArgumentException("Model '" + name + "' has no command");
        this.name = name;
        this.command = List.copyOf(command);
        this.timeout = timeout;
    }

    @Override
    public String name() {
        return name;
    }

    public List<String> command() {
        return command;
    }

    @Override
    public String reply(String prompt) throws IOException {
        List<String> words = new ArrayList<>(command);
        words.add(prompt);

        Process process;
        try {
            process = new ProcessBuilder(Platform.launch(words)).start();
        } catch (IOException e) {
            throw new IOException("Cannot start '" + command.get(0) + "' for model '" + name
                    + "'. Is it installed and on PATH?", e);
        }
        process.getOutputStream().close();

        CompletableFuture<String> output = readAsync(process.getInputStream());
        CompletableFuture<String> errors = readAsync(process.getErrorStream());
        try {
            if (!process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
                process.descendants().forEach(ProcessHandle::destroyForcibly);
                process.destroyForcibly();
                throw new IOException("Model '" + name + "' gave no answer in " + timeout.toSeconds() + " s");
            }
            String answer = output.join().strip();
            if (process.exitValue() != 0) {
                String details = errors.join().strip();
                if (details.isEmpty()) details = answer;
                throw new IOException("Model '" + name + "' failed (exit code " + process.exitValue() + "): "
                        + shorten(details));
            }
            return answer;
        } catch (InterruptedException e) {
            process.descendants().forEach(ProcessHandle::destroyForcibly);
            process.destroyForcibly();
            Thread.currentThread().interrupt();
            throw new IOException("Waiting for model '" + name + "' was interrupted", e);
        }
    }

    private static CompletableFuture<String> readAsync(InputStream stream) {
        return CompletableFuture.supplyAsync(() -> {
            try (stream) {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                stream.transferTo(bytes);
                return bytes.toString(StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }

    private static String shorten(String text) {
        return text.length() <= MAX_ERROR_LENGTH ? text : text.substring(0, MAX_ERROR_LENGTH) + "…";
    }
}
