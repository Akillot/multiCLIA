package tools.terminal_emulation;

import core.Page;
import core.Platform;
import core.app.Command;

import java.util.List;

import org.jetbrains.annotations.NotNull;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Path;
import java.nio.file.Paths;

import static core.ui.configs.DisplayManager.readLine;
import static core.ui.configs.AppearanceConfigs.*;
import static core.ui.configs.DisplayManager.clearTerminal;
import static core.CommandManager.*;
import static core.ui.configs.DisplayManager.displayLogo;
import static core.ui.configs.TextConfigs.*;
import static java.lang.System.out;

public class TerminalPage extends Page {

    public TerminalPage() {
        super("terminal", "Terminal", "Run shell commands");
    }

    @Override
    public List<Command> commands() {
        return List.of(Command.of("run", "Run a shell command", () -> {
            insertControlChars('n', 1);
            executeCommand();
        }));
    }

    public static Path currentDirectory = Paths.get("").toAbsolutePath();

    private static final String[] TERMINAL_ASCII_LOGO = {
            "╔═════════════════════════════════════════════════════════════════════╗",
            "║                                                                     ║",
            "║  ████████╗███████╗██████╗ ███╗   ███╗██╗███╗   ██╗ █████╗ ██╗       ║",
            "║  ╚══██╔══╝██╔════╝██╔══██╗████╗ ████║██║████╗  ██║██╔══██╗██║       ║",
            "║     ██║   █████╗  ██████╔╝██╔████╔██║██║██╔██╗ ██║███████║██║       ║",
            "║     ██║   ██╔══╝  ██╔══██╗██║╚██╔╝██║██║██║╚██╗██║██╔══██║██║       ║",
            "║     ██║   ███████╗██║  ██║██║ ╚═╝ ██║██║██║ ╚████║██║  ██║███████╗  ║",
            "║     ╚═╝   ╚══════╝╚═╝  ╚═╝╚═╝     ╚═╝╚═╝╚═╝  ╚═══╝╚═╝  ╚═╝╚══════╝  ║",
            "║                                                                     ║",
            "╚═════════════════════════════════════════════════════════════════════╝"
    };


    @Override
    protected void drawPage() {
        marginBorder(1, 2);
        clearTerminal();
        displayLogo(getDefaultTextAlignment(),TERMINAL_ASCII_LOGO);
        insertControlChars('n',1);

        displayListOfCommands();
    }

    private static void executeCommand() {
        while (true) {
            try {
                out.print(alignment(getDefaultTextAlignment())
                        + getBackColor(33) + getColor(getLayoutColor())
                        + "Enter command [or quit to leave]:" + RESET + getColor(getLayoutColor()) + " ");
                String input = readLine().trim();

                if (input.equalsIgnoreCase("quit")) {
                    insertControlChars('n', 1);
                    return;
                }

                executeReadOnlyCommand(input);

            } catch (Exception e) {
                message(getBackColor(getRejectionColor()) + "Error: " + e.getMessage() + "." + RESET,
                        getLayoutColor(),
                        getDefaultTextAlignment(),
                        getDefaultDelay(),
                        out::println);
            }
        }
    }

    private static void executeReadOnlyCommand(@NotNull String command) {
        try {
            String[] commands = command.split(" ");

            if (isEditingCommand(commands[0])) {
                blockEditingCommand(commands[0]);
                return;
            }

            if (commands[0].equals("cd")) {
                if (commands.length > 1) changeDirectory(commands[1]);
                else {
                    message(getBackColor(45) + "Usage: cd <directory>" + RESET,
                            getLayoutColor(),
                            getDefaultTextAlignment(),
                            getDefaultDelay(),
                            out::println);
                }
                return;
            }

            if (isViewingCommand(commands[0])) {
                executeViewingCommand(commands);
                return;
            }

            ProcessBuilder processBuilder = new ProcessBuilder(Platform.shell(List.of(commands)));
            processBuilder.directory(currentDirectory.toFile());
            processBuilder.redirectErrorStream(true);

            Process process = processBuilder.start();

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    message(getBackColor(67) + line + RESET,
                            getLayoutColor(),
                            getDefaultTextAlignment(),
                            getDefaultDelay(),
                            out::print);
                }
            }

            int exitCode = process.waitFor();
            if (exitCode != 0) {
                message(getBackColor(getRejectionColor())
                                + "Command failed with exit code: " + exitCode + "." + RESET,
                        getLayoutColor(),
                        getDefaultTextAlignment(),
                        getDefaultDelay(),
                        out::println);
            } else {
                insertControlChars('n', 1);
                message(getBackColor(34) + "Process completed successfully." + RESET,
                        getLayoutColor(),
                        getDefaultTextAlignment(),
                        getDefaultDelay(),
                        out::println);
            }

        } catch (IOException e) {
            message(getBackColor(getRejectionColor()) + "I/O Error while executing command: "
                            + e.getMessage() + "." + RESET,
                    getLayoutColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::println);

        } catch (InterruptedException e) {
            message(getBackColor(getRejectionColor()) + "Process was interrupted: "
                            + e.getMessage() + "." + RESET,
                    getLayoutColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::println);

            Thread.currentThread().interrupt();
        }
    }

    private static boolean isEditingCommand(String command) {
        String[] editingCommands = {"nano", "vim", "vi", "emacs", "gedit",
                "pico", "ed", "sed", "awk", ">>", ">", "multiclia"};
        for (String cmd : editingCommands) if (command.equals(cmd)) return true;
        return false;
    }

    private static boolean isViewingCommand(String command) {
        String[] viewingCommands = {"cat", "less", "more", "head", "tail", "grep", "find", "ls", "dir"};
        for (String cmd : viewingCommands) if (command.equals(cmd)) return true;
        return false;
    }

    private static void executeViewingCommand(String[] commands) throws IOException, InterruptedException {
        ProcessBuilder processBuilder = new ProcessBuilder(Platform.shell(List.of(commands)));
        processBuilder.directory(currentDirectory.toFile());
        processBuilder.redirectErrorStream(true);

        Process process = processBuilder.start();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) {
                message(getBackColor(67) + line + RESET,
                        getLayoutColor(),
                        getDefaultTextAlignment(),
                        getDefaultDelay(),
                        out::print);
            }
        }

        int exitCode = process.waitFor();
        if (exitCode != 0) {
            message(getBackColor(getRejectionColor())
                            + "Command failed with exit code: " + exitCode + "." + RESET,
                    getLayoutColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::println);
        }
    }

    private static void blockEditingCommand(String command) {
        message(getBackColor(getRejectionColor()) +
                        "Sorry, this terminal is in read-only mode and does not support the '"
                        + command + "' command." + RESET,
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::println);

        message(getBackColor(33) + "You can only view files using commands "
                        + "like cat, less, more, etc." + RESET,
                getLayoutColor(),
                getDefaultTextAlignment(),
                getDefaultDelay(),
                out::println);
    }

    private static void changeDirectory(String newPath) {
        Path newDir = currentDirectory.resolve(newPath).normalize();
        if (newDir.toFile().exists() && newDir.toFile().isDirectory()) {
            currentDirectory = newDir;
            message(getBackColor(214) + "Directory changed to: " + currentDirectory + "." + RESET,
                    getLayoutColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::println);
        } else {
            message(getBackColor(getRejectionColor()) + "No such directory: " + newPath + "." + RESET,
                    getLayoutColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::println);
        }
    }
}