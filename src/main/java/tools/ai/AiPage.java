package tools.ai;

import core.Page;
import core.app.Action;
import core.app.Command;
import core.app.Param;
import core.commands.InputSplitter;
import core.external.ExternalApps;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static core.ui.configs.AppearanceConfigs.*;
import static core.ui.configs.DisplayManager.*;
import static core.ui.configs.TextConfigs.*;
import static java.lang.System.out;

public class AiPage extends Page {

    static final String ADD_EXAMPLE = "ai.add claude claude -p";
    static final int AI_COLOR = 204;
    static final int CODE_COLOR = 180;
    private static final String NEW_CHAT = "/new";

    private final AiConfig config;

    public AiPage() {
        this(new AiConfig(ExternalApps.defaultHome().resolve(AiConfig.FILE_NAME)));
    }

    AiPage(AiConfig config) {
        super("ai", "AI", "Chat with the AI models you connect");
        this.config = config;
    }

    @Override
    public List<Command> commands() {
        return List.of(
                new Command("ask", "Chat with your AI model", this::runChat),
                Command.of("list", "Connected models", () -> show(this::list)),
                Command.of("use", "Choose the model to chat with", this::askWhichToUse));
    }

    @Override
    public List<Action> actions() {
        return List.of(
                new Action("ask", "Ask your AI model one question",
                        List.of(Param.rest("prompt", "Your question")),
                        args -> defaultModel().toChatModel().reply(args.require("prompt"))),
                new Action("add", "Connect a model by its command, e.g. " + ADD_EXAMPLE,
                        List.of(Param.required("name", "Name for the model"),
                                Param.rest("command", "Command that answers a prompt")),
                        args -> add(args.require("name"), InputSplitter.split(args.require("command")))),
                new Action("use", "Choose the model to chat with",
                        List.of(Param.required("name", "Model name")),
                        args -> use(args.require("name"))),
                new Action("remove", "Disconnect a model",
                        List.of(Param.required("name", "Model name")),
                        args -> remove(args.require("name"))),
                new Action("list", "Connected models", List.of(), args -> list()));
    }

    String add(String name, List<String> command) throws IOException {
        boolean isDefault = config.add(new AiConfig.Model(name, command, AiConfig.DEFAULT_TIMEOUT));
        return "Connected " + name + ": " + String.join(" ", command)
                + (isDefault ? ". It is your model now, try ai.ask hello" : ". Switch to it with ai.use " + name);
    }

    String use(String name) throws IOException {
        config.use(name);
        return "Now ai uses " + name;
    }

    String remove(String name) throws IOException {
        config.remove(name);
        return "Removed " + name + config.read().defaultModel().map(model -> ". Now ai uses " + model.name()).orElse("");
    }

    String list() throws IOException {
        AiConfig.Loaded loaded = config.read();
        List<String> lines = new ArrayList<>(loaded.problems());
        if (loaded.models().isEmpty()) {
            lines.add(noModelYet());
            return String.join("\n", lines);
        }
        String current = loaded.defaultModel().map(AiConfig.Model::name).orElse("");
        lines.add("AI models in " + config.file() + ":");
        for (AiConfig.Model model : loaded.models()) {
            String mark = model.name().equals(current) ? " (in use)" : "";
            lines.add("  " + model.name() + mark + "  " + String.join(" ", model.command())
                    + (model.directory() == null ? "" : "  in " + model.directory()));
        }
        return String.join("\n", lines);
    }

    AiConfig.Model defaultModel() throws IOException {
        return config.read().defaultModel().orElseThrow(() -> new IllegalStateException(noModelYet()));
    }

    private static String noModelYet() {
        return "No AI model yet. Connect one by the command that answers a prompt: "
                + ADD_EXAMPLE + "  or  ai.add local ollama run qwen3";
    }

    @Override
    protected void drawPage() {
        marginBorder(1, 0);
        clearTerminal();
        insertControlChars('n', 2);

        displayLogo(getDefaultTextAlignment(), AI_ASCII_LOGO);
        insertControlChars('n', 1);

        String model;
        try {
            model = config.read().defaultModel()
                    .map(found -> "Model: " + getColor(getMainColor()) + found.name()
                            + getColor(getLayoutColor()) + "  " + String.join(" ", found.command()))
                    .orElse(noModelYet());
        } catch (IOException e) {
            model = "Cannot read " + config.file() + ": " + e.getMessage();
        }
        message(model, getLayoutColor(), getDefaultTextAlignment(), 0, out::println);

        displayListOfCommands();
    }

    private boolean runChat() {
        ChatModel model;
        try {
            model = defaultModel().toChatModel();
        } catch (IOException | IllegalStateException e) {
            displayError(e);
            return false;
        }

        Chat chat = new Chat();
        clearTerminal();
        insertControlChars('n', 1);
        message("Chat with " + getColor(AI_COLOR) + model.name() + getColor(getLayoutColor())
                        + ". Type " + getColor(getMainColor()) + NEW_CHAT + getColor(getLayoutColor())
                        + " to start over, press " + getColor(getMainColor()) + "Enter"
                        + getColor(getLayoutColor()) + " on an empty line to leave.",
                getLayoutColor(), getDefaultTextAlignment(), 0, out::println);

        while (true) {
            insertControlChars('n', 1);
            out.print(alignment(getDefaultTextAlignment()) + getColor(getMainColor()) + "> " + getColor(getLayoutColor()));
            String question = readLine().trim();
            if (question.isEmpty()) return true;
            if (question.equalsIgnoreCase(NEW_CHAT)) {
                chat.clear();
                message("Started a new conversation.", getLayoutColor(), getDefaultTextAlignment(), 0, out::println);
                continue;
            }

            out.print(alignment(getDefaultTextAlignment()) + getColor(getLayoutColor()) + "thinking…");
            out.flush();
            try {
                String answer = chat.ask(model, question);
                out.print("\r\033[2K");
                printAnswer(model.name(), answer);
            } catch (IOException e) {
                out.print("\r\033[2K");
                message("Error: " + e.getMessage(), getRejectionColor(), getDefaultTextAlignment(), 0, out::println);
            }
        }
    }

    private static void printAnswer(String name, String answer) {
        String indent = alignment(getDefaultTextAlignment());
        out.println(indent + getColor(AI_COLOR) + name + RESET);
        int width = Math.max(20, contentWidth() - indent.length() - 3);
        Markdown.Style style = new Markdown.Style(getColor(getLayoutColor()), getColor(AI_COLOR), getColor(CODE_COLOR));
        for (String line : Markdown.render(answer, width, style)) {
            out.println(indent + "  " + getColor(getLayoutColor()) + line + RESET);
        }
    }

    private boolean askWhichToUse() {
        show(this::list);
        out.print(alignment(getDefaultTextAlignment()) + getColor(getLayoutColor()) + "Model to use [Enter to keep]: ");
        String name = readLine().trim();
        if (!name.isEmpty()) show(() -> use(name));
        return false;
    }

    private interface Step {
        String run() throws Exception;
    }

    private static void show(Step step) {
        try {
            displayResult(step.run());
        } catch (Exception e) {
            displayError(e);
        }
    }

    private static final String[] AI_ASCII_LOGO = {
            "╔═══════════════╗",
            "║               ║",
            "║   █████╗ ██╗  ║",
            "║  ██╔══██╗██║  ║",
            "║  ███████║██║  ║",
            "║  ██╔══██║██║  ║",
            "║  ██║  ██║██║  ║",
            "║  ╚═╝  ╚═╝╚═╝  ║",
            "║               ║",
            "╚═══════════════╝"
    };
}
