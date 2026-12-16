package tools.ai;

import core.Page;
import core.app.Action;
import core.app.Command;
import core.app.Param;
import core.agent.ActionCatalog;

import core.agent.DoTask;
import core.agent.StepLoop;
import core.commands.ActionRunner;
import core.commands.CommandHandler;
import core.commands.InputSplitter;
import core.ui.input.ConsoleInput;
import core.external.ExternalApps;
import core.ui.Markdown;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static core.ui.configs.AppearanceConfigs.*;
import static core.ui.configs.DisplayManager.*;
import static core.ui.configs.TextConfigs.*;
import static java.lang.System.out;

public class AiPage extends Page {

    static final String ADD_EXAMPLE = "ai.add claude claude -p";
    static final String ENDPOINT_EXAMPLE = "ai.add local --endpoint http://localhost:11434 --model qwen3:8b";
    static final int TEXT_COLOR = Markdown.TEXT_COLOR;
    static final int DIM_COLOR = 245;
    static final int ERROR_COLOR = 167;
    private static final String NEW_CHAT = "/new";
    static final java.time.Duration PLAN_TIMEOUT = java.time.Duration.ofSeconds(120);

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
                        args -> defaultModel().toChatModel().reply(args.require("prompt")),
                        Action.Output.MARKDOWN),
                new Action("do", "Let your local model do a task with several apps, e.g. do find the weather where my IP is and note it",
                        List.of(Param.rest("task", "What to do, in your own words")),
                        args -> doTask(args.require("task"))),
                new Action("add", "Connect a model by its command, e.g. " + ADD_EXAMPLE + ", or a local one: " + ENDPOINT_EXAMPLE,
                        List.of(Param.required("name", "Name for the model"),
                                Param.rest("command", "Command that answers a prompt")),
                        args -> add(args.require("name"), InputSplitter.split(args.require("command")))).changing(),
                new Action("use", "Choose the model to chat with",
                        List.of(Param.required("name", "Model name")),
                        args -> use(args.require("name"))).changing(),
                new Action("remove", "Disconnect a model",
                        List.of(Param.required("name", "Model name")),
                        args -> remove(args.require("name"))).changing(),
                new Action("list", "Connected models", List.of(), args -> list()));
    }

    String add(String name, List<String> command) throws IOException {
        AiConfig.Model model = modelFromWords(name, command);
        boolean isDefault = config.add(model);
        return "Connected " + name + ": " + model.describe()
                + (isDefault ? ". It is your model now, try ai.ask hello" : ". Switch to it with ai.use " + name);
    }

    static AiConfig.Model modelFromWords(String name, List<String> words) {
        if (words.isEmpty() || !words.get(0).equals("--endpoint")) {
            return new AiConfig.Model(name, words, AiConfig.DEFAULT_TIMEOUT);
        }
        if (words.size() != 4 || !words.get(2).equals("--model")) {
            throw new IllegalArgumentException("Usage: " + ENDPOINT_EXAMPLE);
        }
        URI endpoint;
        try {
            endpoint = URI.create(words.get(1));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Not a URL: '" + words.get(1) + "'. Usage: " + ENDPOINT_EXAMPLE);
        }
        return AiConfig.Model.atEndpoint(name, endpoint, words.get(3), AiConfig.DEFAULT_TIMEOUT);
    }

    String doTask(String task) throws IOException {
        AiConfig.Model model = defaultModel();
        if (!model.atEndpoint()) {
            throw new IllegalStateException("ai.do needs a local model reached by an endpoint, '" + model.name()
                    + "' is started by a command. Connect one: " + ENDPOINT_EXAMPLE + ", then ai.use local");
        }
        ChatEndpoint endpoint = (ChatEndpoint) model.toChatModel();
        core.agent.Chat chat = (messages, schema) -> endpoint.reply(messages.stream()
                .map(message -> new ChatEndpoint.Message(message.role(), message.content())).toList(), schema, false, PLAN_TIMEOUT);
        ActionRunner runner = new ActionRunner(CommandHandler.registry());
        StepLoop.Executor executor = (action, args) -> {
            List<String> words = new ArrayList<>();
            words.add(action);
            words.addAll(args);
            return runner.run(words);
        };
        DoTask.Console console = new DoTask.Console() {
            @Override
            public boolean interactive() {
                return System.console() != null;
            }

            @Override
            public void show(String text) {
                out.println(text);
            }

            @Override
            public Optional<String> ask(String prompt) {
                List<String> lines = prompt.lines().toList();
                lines.subList(0, lines.size() - 1).forEach(out::println);
                out.print(lines.get(lines.size() - 1));
                return ConsoleInput.readText();
            }
        };
        return new DoTask(chat, ActionCatalog.of(CommandHandler.registry()), executor, console).run(task);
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
            lines.add("  " + model.name() + mark + "  " + model.describe()
                    + (model.directory() == null ? "" : "  in " + model.directory()));
        }
        return String.join("\n", lines);
    }

    AiConfig.Model defaultModel() throws IOException {
        return config.read().defaultModel().orElseThrow(() -> new IllegalStateException(noModelYet()));
    }

    private static String noModelYet() {
        return "No AI model yet. Connect one by the command that answers a prompt: "
                + ADD_EXAMPLE + "  or a local model: " + ENDPOINT_EXAMPLE;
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
                            + getColor(getLayoutColor()) + "  " + found.describe())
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
        String indent = alignment(getDefaultTextAlignment());
        String command = model instanceof CommandModel commandModel ? String.join(" ", commandModel.command())
                : model instanceof ChatEndpoint endpoint ? endpoint.model() + " at " + endpoint.endpoint() : "";
        for (String line : banner(model.name(), command, chatWidth(indent))) out.println(indent + line + RESET);
        out.println(indent + getColor(DIM_COLOR) + " " + NEW_CHAT + " new conversation   ·   Enter on an empty line to leave" + RESET);

        while (true) {
            insertControlChars('n', 1);
            out.print(indent + getColor(DIM_COLOR) + "> " + getColor(TEXT_COLOR));
            String question = readLine().trim();
            out.print(RESET);
            if (question.isEmpty()) return true;
            if (question.equalsIgnoreCase(NEW_CHAT)) {
                chat.clear();
                out.println(indent + getColor(DIM_COLOR) + "  new conversation" + RESET);
                continue;
            }

            out.print(indent + getColor(DIM_COLOR) + "  thinking…" + RESET);
            out.flush();
            try {
                String answer = chat.ask(model, question);
                out.print("\r\033[2K");
                printAnswer(model.name(), answer, indent);
            } catch (IOException e) {
                out.print("\r\033[2K");
                Markdown.Style style = new Markdown.Style(getColor(ERROR_COLOR), getColor(ERROR_COLOR), getColor(ERROR_COLOR));
                for (String line : Markdown.render(e.getMessage(), chatWidth(indent), style)) {
                    out.println(indent + "  " + line + RESET);
                }
            }
        }
    }

    private static int chatWidth(String indent) {
        return Math.max(30, contentWidth() - indent.length() - 3);
    }

    static List<String> banner(String name, String command, int width) {
        String frame = getColor(getLayoutColor());
        int inner = Math.max(10, width - 2);
        String title = "─ " + getColor(getMainColor()) + "AI" + frame + " ";
        List<String> lines = new ArrayList<>();
        lines.add(frame + "┌" + title + "─".repeat(Math.max(0, inner - 5)) + "┐");
        lines.add(boxLine(frame, getColor(TEXT_COLOR), name, inner));
        if (!command.isEmpty()) lines.add(boxLine(frame, getColor(DIM_COLOR), command, inner));
        lines.add(frame + "└" + "─".repeat(inner) + "┘");
        return lines;
    }

    private static String boxLine(String frame, String color, String text, int inner) {
        int room = inner - 2;
        String shown = text.length() <= room ? text : text.substring(0, Math.max(0, room - 1)) + "…";
        return frame + "│ " + color + shown + " ".repeat(room - shown.length()) + frame + " │";
    }

    private static void printAnswer(String name, String answer, String indent) {
        out.println();
        out.println(indent + getColor(TEXT_COLOR) + Markdown.BOLD + name + RESET);
        for (String line : Markdown.render(answer, chatWidth(indent), Markdown.terminalStyle())) {
            out.println(indent + "  " + getColor(TEXT_COLOR) + line + RESET);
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
