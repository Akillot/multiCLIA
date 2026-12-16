package tools.ai;

import java.io.PrintStream;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class FakeChatCli {

    private FakeChatCli() {}

    static List<String> command(String mode) {
        String classPath;
        try {
            classPath = Path.of(FakeChatCli.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
        return new ArrayList<>(List.of(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp", classPath, FakeChatCli.class.getName(), mode));
    }

    public static void main(String[] args) throws Exception {
        PrintStream out = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        String mode = args[0];
        String prompt = args.length > 1 || mode.equals("stdin") || mode.equals("slow")
                ? args[args.length - 1]
                : new String(System.in.readAllBytes(), StandardCharsets.UTF_8);
        switch (mode) {
            case "echo" -> out.println("  answer: " + prompt + "  ");
            case "agent", "agent-b" -> {
                int start = prompt.indexOf("\nUser: ") + 7;
                String question = prompt.substring(start, prompt.indexOf('\n', start));
                String answer = (mode.equals("agent") ? "answer: " : "answer B: ") + question;
                String escaped = answer.replace("\\", "\\\\").replace("\"", "\\\"");
                out.println("Sure!\n{\"action\": \"done\", \"args\": [\"" + escaped + "\"]}");
            }
            case "args" -> out.println(args.length - 1);
            case "pwd" -> out.println(Path.of("").toAbsolutePath());
            case "stdin" -> out.println("read " + System.in.readAllBytes().length + " bytes");
            case "noisy" -> {
                String line = "x".repeat(1000);
                for (int i = 0; i < 200; i++) System.err.println(line);
                out.println("done");
            }
            case "fail" -> {
                System.err.println("not logged in");
                System.exit(3);
            }
            case "slow" -> Thread.sleep(60_000);
            default -> throw new IllegalArgumentException(mode);
        }
    }
}
