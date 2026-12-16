package core.init;

import core.AppVersion;
import core.commands.ActionRunner;
import core.commands.InputSplitter;

import java.io.PrintStream;
import java.util.List;

public final class OneShot {

    static final int OK = 0;
    static final int FAILED = 1;
    static final int WRONG_USAGE = 2;

    static final String USAGE = """
            Usage: multiclia                     open the menu
                   multiclia <app.action> [args]  run one action and print its result
                   multiclia --version            print the version
                   multiclia --mcp                serve the actions to AI models over MCP
                   multiclia --mcp-config         print the MCP config for an AI tool
            Example: multiclia crypto.hash "some text\"""";

    private static volatile boolean running;

    private OneShot() {}

    public static boolean running() {
        return running;
    }

    static int run(List<String> args, ActionRunner runner, PrintStream out, PrintStream err) {
        String first = args.get(0);
        if (first.equals("--version") || first.equals("-v")) {
            out.println("MultiCLIA " + AppVersion.number() + " " + AppVersion.name());
            return OK;
        }
        if (first.equals("--help") || first.equals("-h")) {
            out.println(USAGE);
            return OK;
        }

        String line = InputSplitter.join(args);
        if (!ActionRunner.isActionCall(line)) {
            err.println("'" + first + "' is not an action. Use app.action, e.g. time.now");
            err.println(USAGE);
            return WRONG_USAGE;
        }

        PrintStream screen = System.out;
        System.setOut(err);
        running = true;
        try {
            String result = runner.run(args);
            if (!result.isEmpty()) out.println(result);
            return OK;
        } catch (Exception e) {
            err.println(e.getMessage() == null ? e.toString() : e.getMessage());
            return FAILED;
        } finally {
            running = false;
            System.setOut(screen);
        }
    }
}
