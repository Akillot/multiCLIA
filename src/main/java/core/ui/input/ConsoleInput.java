package core.ui.input;

import org.jline.keymap.KeyMap;
import org.jline.reader.Binding;
import org.jline.reader.EndOfFileException;
import org.jline.reader.LineReader;
import org.jline.reader.LineReaderBuilder;
import org.jline.reader.Reference;
import org.jline.reader.UserInterruptException;
import org.jline.terminal.Terminal;
import org.jline.terminal.TerminalBuilder;
import org.jline.utils.AttributedString;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Scanner;

public final class ConsoleInput {

    private static final int EXIT_BY_CTRL_C = 130;
    private static final long POLL_MILLIS = 100;
    private static final Map<String, String[]> KEYS = Map.of(
            LineReader.BACKWARD_CHAR, new String[]{"\033[D", "\033OD", "\033[1;2D"},
            LineReader.FORWARD_CHAR, new String[]{"\033[C", "\033OC", "\033[1;2C"},
            LineReader.BACKWARD_WORD, new String[]{"\033[1;3D", "\033[1;5D"},
            LineReader.FORWARD_WORD, new String[]{"\033[1;3C", "\033[1;5C"},
            LineReader.UP_LINE_OR_HISTORY, new String[]{"\033[A", "\033OA", "\033[1;2A"},
            LineReader.DOWN_LINE_OR_HISTORY, new String[]{"\033[B", "\033OB", "\033[1;2B"},
            LineReader.BEGINNING_OF_LINE, new String[]{"\033[H", "\033OH", "\033[1~"},
            LineReader.END_OF_LINE, new String[]{"\033[F", "\033OF", "\033[4~"},
            LineReader.DELETE_CHAR, new String[]{"\033[3~"});

    private static Scanner scanner;
    private static Terminal terminal;
    private static CurrentLine currentLine;
    private static LineReader commandReader;
    private static LineReader pageReader;
    private static LineReader textReader;
    private static final LineCompletion COMPLETION = new LineCompletion();
    private static final java.util.logging.Logger JLINE_LOG = java.util.logging.Logger.getLogger("org.jline");

    private ConsoleInput() {}

    public static synchronized void enableLineEditing() {
        JLINE_LOG.setLevel(java.util.logging.Level.SEVERE);
        WindowsConsole.prepare();
        if (terminal != null || System.console() == null) return;
        try {
            terminal = TerminalBuilder.builder().system(true).dumb(false).build();
        } catch (IOException | RuntimeException e) {
            return;
        }

        commandReader = reader(COMPLETION);
        pageReader = reader(COMPLETION);
        pageReader.setVariable(LineReader.DISABLE_HISTORY, true);
        textReader = reader(new LineCompletion());
        textReader.setVariable(LineReader.DISABLE_HISTORY, true);

        Charset charset = outputCharset();
        currentLine = new CurrentLine(System.out, charset);
        System.setOut(new PrintStream(currentLine, true, charset));
    }

    public static int terminalWidth() {
        return terminal == null ? 0 : terminal.getWidth();
    }

    public static Optional<String> readText() {
        return read(textReader);
    }

    public static Optional<String> readCommand(List<Suggestion> suggestions) {
        COMPLETION.use(suggestions);
        return read(commandReader);
    }

    public static Optional<String> readPageCommand(List<Suggestion> suggestions) {
        COMPLETION.use(suggestions);
        return read(pageReader);
    }

    public static boolean waitForEnter(long millis) throws InterruptedException {
        long end = System.currentTimeMillis() + millis;
        long left;
        while ((left = end - System.currentTimeMillis()) > 0) {
            Thread.sleep(Math.min(POLL_MILLIS, left));
            if (terminal != null && enterPressed()) return true;
        }
        return false;
    }

    private static boolean enterPressed() {
        try {
            if (System.in.available() == 0) return false;
            while (System.in.available() > 0) {
                System.in.read();
            }
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private static Optional<String> read(LineReader reader) {
        if (reader == null) return readPlain();

        String prompt = currentLine.text();
        returnToPromptStart(prompt);
        try {
            return Optional.of(reader.readLine(prompt.replace("%", "%%")));
        } catch (EndOfFileException e) {
            return Optional.empty();
        } catch (UserInterruptException e) {
            System.exit(EXIT_BY_CTRL_C);
            return Optional.empty();
        } finally {
            currentLine.clear();
        }
    }

    private static Optional<String> readPlain() {
        if (scanner == null) scanner = new Scanner(System.in);
        return scanner.hasNextLine() ? Optional.of(scanner.nextLine()) : Optional.empty();
    }

    private static void returnToPromptStart(String prompt) {
        int rowsAbove = rowsAbove(AttributedString.fromAnsi(prompt).columnLength(), terminal.getWidth());
        System.out.print((rowsAbove > 0 ? "\033[" + rowsAbove + "A" : "") + "\r");
        System.out.flush();
    }

    static int rowsAbove(int promptColumns, int terminalWidth) {
        return terminalWidth <= 0 || promptColumns == 0 ? 0 : (promptColumns - 1) / terminalWidth;
    }

    private static LineReader reader(LineCompletion completion) {
        LineReader reader = LineReaderBuilder.builder()
                .terminal(terminal)
                .completer(completion)
                .parser(completion)
                .variable(LineReader.ERRORS, 0)
                .option(LineReader.Option.CASE_INSENSITIVE, true)
                .option(LineReader.Option.MENU_COMPLETE, true)
                .option(LineReader.Option.DISABLE_EVENT_EXPANSION, true)
                .option(LineReader.Option.BRACKETED_PASTE, false)
                .build();
        KeyMap<Binding> keys = reader.getKeyMaps().get(LineReader.MAIN);
        KEYS.forEach((widget, sequences) -> keys.bind(new Reference(widget), sequences));
        return reader;
    }

    private static Charset outputCharset() {
        if (WindowsConsole.isUtf8()) return StandardCharsets.UTF_8;
        String name = System.getProperty("stdout.encoding", System.getProperty("sun.stdout.encoding"));
        return name == null ? Charset.defaultCharset() : Charset.forName(name);
    }
}
