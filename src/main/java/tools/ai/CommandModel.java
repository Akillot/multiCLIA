package tools.ai;

import core.Platform;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

public final class CommandModel implements ChatModel {

    public enum PromptInput { STDIN, ARGUMENT }

    private static final int MAX_ERROR_LENGTH = 500;
    private static final Executor OWN_THREAD = task -> {
        Thread thread = new Thread(task, "model-io");
        thread.setDaemon(true);
        thread.start();
    };
    private static final String UNSAFE_ON_WINDOWS = "\"&|<>^%!";

    private final String name;
    private final List<String> command;
    private final Duration timeout;
    private final PromptInput input;
    private final Path directory;

    public CommandModel(String name, List<String> command, Duration timeout) {
        this(name, command, timeout, PromptInput.STDIN, null);
    }

    public CommandModel(String name, List<String> command, Duration timeout, PromptInput input) {
        this(name, command, timeout, input, null);
    }

    public CommandModel(String name, List<String> command, Duration timeout, PromptInput input, Path directory) {
        if (command.isEmpty()) throw new IllegalArgumentException("Model '" + name + "' has no command");
        this.name = name;
        this.command = List.copyOf(command);
        this.timeout = timeout;
        this.input = input;
        this.directory = directory;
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
        if (input == PromptInput.ARGUMENT) {
            requireSafeArgument(prompt, Platform.isWindows());
            words.add(prompt);
        }

        ProcessBuilder builder = new ProcessBuilder(Platform.launch(words));
        if (directory != null) {
            if (!Files.isDirectory(directory)) {
                throw new IOException("Folder " + directory + " for model '" + name + "' does not exist");
            }
            builder.directory(directory.toFile());
        }

        Process process;
        try {
            process = builder.start();
        } catch (IOException e) {
            throw new IOException("Cannot start '" + command.get(0) + "' for model '" + name
                    + "'. Is it installed and on PATH?", e);
        }
        CompletableFuture<String> output = readAsync(process.getInputStream());
        CompletableFuture<String> errors = readAsync(process.getErrorStream());
        writeAsync(process.getOutputStream(), input == PromptInput.STDIN ? prompt : "");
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

    void requireSafeArgument(String prompt, boolean windows) {
        if (!windows) return;
        for (char c : prompt.toCharArray()) {
            if (UNSAFE_ON_WINDOWS.indexOf(c) >= 0) {
                throw new IllegalArgumentException("Model '" + name + "' gets the question as an argument, and on Windows "
                        + "the character " + c + " could change the command. Remove it, or let the model read "
                        + "the question from standard input: delete \"prompt\": \"argument\" in ai.json");
            }
        }
    }

    private static void writeAsync(OutputStream stream, String text) {
        CompletableFuture.runAsync(() -> {
            try (stream) {
                stream.write(text.getBytes(StandardCharsets.UTF_8));
            } catch (IOException ignored) {
            }
        }, OWN_THREAD);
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
        }, OWN_THREAD);
    }

    private static String shorten(String text) {
        return text.length() <= MAX_ERROR_LENGTH ? text : text.substring(0, MAX_ERROR_LENGTH) + "…";
    }
}
