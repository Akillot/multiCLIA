package tools.ai;

import core.Page;
import core.app.Action;
import core.app.Command;
import core.app.Param;
import core.agent.ActionCatalog;

import core.agent.DoTask;
import core.agent.StepLoop;
import core.agent.TextChat;
import core.init.OneShot;
import core.ui.Spinner;
import core.ui.input.Suggestion;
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
    static final int AGENT_ANSWER_COLOR = 252;
    static final String LOCAL_EXAMPLE_MODEL = "qwen3:8b";
    static final String LOCAL_EXAMPLE_ENDPOINT = "http://localhost:11434";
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
                Command.of("change", "Switch the model in use, Tab lists your models", this::chooseModel),
                Command.of("add", "Connect a model: a local one or a command like claude -p", this::askWhatToAdd));
    }

    @Override
    public List<Action> actions() {
        return List.of(
                new Action("ask", "Ask your AI model, or give it a task: it answers, or uses MultiCLIA apps and asks before changing anything",
                        List.of(Param.rest("prompt", "Your question or task")),
                        args -> ask(args.require("prompt")),
                        Action.Output.MARKDOWN),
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

    String ask(String task) throws IOException {
        AiConfig.Model model = defaultModel();
        boolean terminal = System.console() != null;
        boolean menu = terminal && !OneShot.running();
        String indent = menu ? alignment(getDefaultTextAlignment()) : "";
        core.agent.Chat base = chatFor(model.toChatModel());
        core.agent.Chat chat = (messages, schema) -> {
            try (Spinner ignored = Spinner.start(System.out, indent + "  " + getColor(DIM_COLOR), "Thinking" + RESET, terminal)) {
                return base.reply(messages, schema);
            }
        };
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
                String color = menu ? getColor(DIM_COLOR) : "";
                text.lines().forEach(line -> out.println(indent + color + line + (menu ? RESET : "")));
            }

            @Override
            public Optional<String> ask(String prompt) {
                List<String> lines = prompt.lines().toList();
                lines.subList(0, lines.size() - 1).forEach(line -> out.println(indent + line));
                out.print(indent + lines.get(lines.size() - 1));
                return ConsoleInput.readText();
            }
        };
        DoTask.Report report = new DoTask(chat, ActionCatalog.of(CommandHandler.registry()), executor, console).report(task);
        if (!menu) return report.text();
        String color = getColor(report.finished() ? AGENT_ANSWER_COLOR : ERROR_COLOR);
        Markdown.Style style = new Markdown.Style(color, color + Markdown.BOLD, getColor(Markdown.CODE_COLOR));
        List<String> answer = Markdown.render(report.headline().strip(), chatWidth(indent), style);
        String stepsColor = getColor(getLayoutColor());
        int stepLines = report.steps().isEmpty() ? 0 : (int) report.steps().lines().count();
        List<String> block = answerBlock(report.steps(), answer);
        for (int i = 0; i < block.size(); i++) {
            String line = block.get(i);
            boolean isStep = i >= 1 && i <= stepLines;
            out.println(line.isEmpty() ? "" : indent + (isStep ? stepsColor : color) + line + RESET);
        }
        return "";
    }

    static List<String> answerBlock(String steps, List<String> answer) {
        List<String> block = new ArrayList<>();
        block.add("");
        if (!steps.isEmpty()) {
            block.addAll(steps.lines().map(String::stripTrailing).toList());
            block.add("");
        }
        List<String> lines = new ArrayList<>(answer.stream()
                .map(line -> Markdown.visibleLength(line) == 0 ? "" : line).toList());
        while (!lines.isEmpty() && lines.get(0).isEmpty()) lines.remove(0);
        while (!lines.isEmpty() && lines.get(lines.size() - 1).isEmpty()) lines.remove(lines.size() - 1);
        block.addAll(lines);
        block.add("");
        return block;
    }

    public static void warmUpInBackground() {
        Thread thread = new Thread(() -> {
            try {
                AiConfig.Loaded loaded = new AiConfig(ExternalApps.defaultHome().resolve(AiConfig.FILE_NAME)).read();
                Optional<AiConfig.Model> model = loaded.defaultModel().filter(AiConfig.Model::atEndpoint);
                if (model.isEmpty()) return;
                ((ChatEndpoint) model.get().toChatModel()).warmUp(warmUpMessages());
            } catch (Exception ignored) {
            }
        }, "ai-warm-up");
        thread.setDaemon(true);
        thread.start();
    }

    static List<ChatEndpoint.Message> warmUpMessages() {
        String system = StepLoop.systemPrompt(ActionCatalog.builtIn(CommandHandler.registry()));
        return List.of(ChatEndpoint.Message.system(system), ChatEndpoint.Message.user("hi"));
    }

    static core.agent.Chat chatFor(ChatModel model) {
        if (model instanceof ChatEndpoint endpoint) {
            return (messages, schema) -> endpoint.reply(messages.stream()
                    .map(message -> new ChatEndpoint.Message(message.role(), message.content())).toList(), schema, false, PLAN_TIMEOUT);
        }
        return TextChat.of(model::reply);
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

            try {
                String answer;
                try (Spinner ignored = Spinner.start(System.out, indent + "  " + getColor(DIM_COLOR), "Thinking" + RESET, true)) {
                    answer = chat.ask(model, question);
                }
                printAnswer(model.name(), answer, indent);
            } catch (IOException e) {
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

    private void askWhatToAdd() {
        String indent = alignment(getDefaultTextAlignment());
        String layout = getColor(getLayoutColor());
        String main = getColor(getMainColor());
        out.print(indent + layout + "Local model through Ollama? [" + main + "Y" + layout + "/n]: ");
        String local = readLine().trim().toLowerCase(java.util.Locale.ROOT);
        boolean isLocal = local.isEmpty() || local.startsWith("y") || local.startsWith("д");
        List<String> words;
        String suggested;
        if (isLocal) {
            out.print(indent + layout + "Model [Enter for " + main + LOCAL_EXAMPLE_MODEL + layout + "]: ");
            String remote = readLine().trim();
            if (remote.isEmpty()) remote = LOCAL_EXAMPLE_MODEL;
            out.print(indent + layout + "Server [Enter for " + main + LOCAL_EXAMPLE_ENDPOINT + layout + "]: ");
            String endpoint = readLine().trim();
            if (endpoint.isEmpty()) endpoint = LOCAL_EXAMPLE_ENDPOINT;
            words = List.of("--endpoint", endpoint, "--model", remote);
            suggested = remote.contains(":") ? remote.substring(0, remote.indexOf(':')) : remote;
        } else {
            out.print(indent + layout + "Command that answers a prompt, e.g. " + main + "claude -p" + layout + ": ");
            String command = readLine().trim();
            if (command.isEmpty()) return;
            words = InputSplitter.split(command);
            suggested = words.get(0);
        }
        out.print(indent + layout + "Name [Enter for " + main + suggested + layout + "]: ");
        String name = readLine().trim();
        String chosen = name.isEmpty() ? suggested : name;
        show(() -> add(chosen, words));
    }

    static List<Suggestion> modelChoices(AiConfig.Loaded loaded) {
        String inUse = loaded.defaultModel().map(AiConfig.Model::name).orElse("");
        return loaded.models().stream()
                .map(model -> new Suggestion(model.name(),
                        model.describe() + (model.name().equals(inUse) ? "  (in use)" : ""), false))
                .toList();
    }

    private void chooseModel() {
        List<Suggestion> choices;
        try {
            choices = modelChoices(config.read());
        } catch (IOException e) {
            displayError(e);
            return;
        }
        if (choices.isEmpty()) {
            displayResult(noModelYet());
            return;
        }
        String layout = getColor(getLayoutColor());
        out.print(alignment(getDefaultTextAlignment()) + layout + "Model [" + getColor(getMainColor()) + "Tab" + layout
                + " to list, Enter to keep]: ");
        String name = readPageCommand(choices).trim();
        if (!name.isEmpty()) show(() -> use(name));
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
