package core.init;

import core.commands.ActionRunner;
import core.commands.CommandHandler;
import core.mcp.McpServer;
import core.ui.input.ConsoleInput;
import core.ui.pages.MenuPage;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.net.URISyntaxException;
import java.nio.file.Path;
import java.util.List;

import static core.ui.configs.DisplayManager.clearScreen;
import static core.ui.configs.TextConfigs.insertControlChars;

public class AppLauncher {
    public static void main(String[] args) {
        if (args.length == 1 && args[0].equals("--mcp")) {
            System.exit(serveMcp());
        }
        if (args.length == 1 && args[0].equals("--mcp-config")) {
            System.out.println(McpServer.clientConfig("java", jarPath()));
            System.exit(0);
        }
        ConsoleInput.enableLineEditing();
        if (args.length > 0) {
            System.exit(runOnce(List.of(args)));
        }
        tools.ai.AiPage.warmUpInBackground();
        clearScreen();
        insertControlChars('n',1);
        MenuPage.displayMenu();
    }

    private static int serveMcp() {
        FileOutputStream protocol = new FileOutputStream(FileDescriptor.out);
        System.setOut(System.err);
        try {
            new McpServer(CommandHandler.registry()).serve(System.in, protocol);
            return 0;
        } catch (IOException e) {
            System.err.println("MCP server stopped: " + e.getMessage());
            return 1;
        }
    }

    private static String jarPath() {
        try {
            return Path.of(AppLauncher.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    private static int runOnce(List<String> args) {
        PrintStream out = System.out;
        CommandHandler.externalApps().reloadAll();
        try {
            return OneShot.run(args, new ActionRunner(CommandHandler.registry()), out, System.err);
        } finally {
            CommandHandler.externalApps().stopAllNow();
        }
    }
}
