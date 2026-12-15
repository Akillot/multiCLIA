package core.ui.input;

import core.Platform;
import org.fusesource.jansi.internal.Kernel32;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

final class WindowsConsole {

    private static final int UTF_8_CODE_PAGE = 65001;
    private static final int ENABLE_VIRTUAL_TERMINAL_PROCESSING = 0x0004;

    private static boolean utf8;

    private WindowsConsole() {}

    static synchronized void prepare() {
        if (!Platform.isWindows() || utf8) return;
        try {
            Kernel32.SetConsoleOutputCP(UTF_8_CODE_PAGE);
            long output = Kernel32.GetStdHandle(Kernel32.STD_OUTPUT_HANDLE);
            int[] mode = new int[1];
            if (Kernel32.GetConsoleMode(output, mode) != 0) {
                Kernel32.SetConsoleMode(output, mode[0] | ENABLE_VIRTUAL_TERMINAL_PROCESSING);
            }
            System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8));
            System.setErr(new PrintStream(new FileOutputStream(FileDescriptor.err), true, StandardCharsets.UTF_8));
            utf8 = true;
        } catch (LinkageError | RuntimeException e) {
            utf8 = false;
        }
    }

    static boolean isUtf8() {
        return utf8;
    }
}
