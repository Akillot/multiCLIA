package core.external;

import core.app.Action;
import core.app.App;
import core.app.Args;
import core.app.Param;
import core.commands.InputSplitter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

public final class AppsApp implements App {

    private final Supplier<ExternalApps> externalApps;
    private final BiConsumer<App, Supplier<String>> openPage;

    public AppsApp(Supplier<ExternalApps> externalApps, BiConsumer<App, Supplier<String>> openPage) {
        this.externalApps = externalApps;
        this.openPage = openPage;
    }

    @Override public String id() { return "apps"; }
    @Override public String name() { return "Apps"; }
    @Override public String description() { return "Connect MCP servers and manage external apps"; }

    @Override
    public List<Action> actions() {
        return List.of(
                new Action("list", "List external apps", List.of(), args -> list()),
                new Action("add-mcp", "Connect an MCP server by the command that starts it",
                        List.of(Param.required("id", "Name for its commands"),
                                Param.rest("command", "Command that starts the server")), this::addMcp).changing(),
                new Action("reload", "Reload one app or all of them after an edit",
                        List.of(Param.optional("id", "App id")), this::reload).changing(),
                new Action("remove", "Disconnect an MCP server or move an app folder to the trash",
                        List.of(Param.required("id", "App id")), this::remove).changing());
    }

    @Override
    public void run() {
        openPage.accept(this, this::list);
    }

    private String list() {
        ExternalApps apps = externalApps.get();
        if (apps.all().isEmpty()) {
            return "No external apps yet. Connect an MCP server with apps.add-mcp, "
                    + "or put an app folder into " + apps.appsDir() + " and type apps.reload";
        }

        List<String> lines = new ArrayList<>();
        lines.add("External apps (folders in " + apps.appsDir() + ", MCP servers in " + apps.mcpConfigFile() + "):");
        for (ExternalApp app : apps.all()) {
            lines.add(("  " + app.id() + " " + (app.isFromConfig() ? "mcp" : app.version())).stripTrailing()
                    + (app.isRunning() ? " (running)" : "")
                    + (app.description().isEmpty() ? "" : " - " + app.description()));
        }
        return String.join("\n", lines);
    }

    private String reload(Args args) throws IOException {
        Optional<String> id = args.get("id");
        if (id.isPresent()) {
            externalApps.get().reload(id.get());
            return "Reloaded " + id.get();
        }

        List<String> lines = new ArrayList<>(externalApps.get().reloadAll());
        lines.add("Loaded external apps: " + externalApps.get().all().size());
        return String.join("\n", lines);
    }

    private String remove(Args args) throws IOException {
        String id = args.require("id");
        return "Removed " + id + ". " + externalApps.get().remove(id);
    }

    private String addMcp(Args args) throws IOException {
        List<String> command = InputSplitter.split(args.require("command"));
        ExternalApp app = externalApps.get().addMcp(args.require("id"), command);
        List<String> names = app.actions().stream().map(action -> app.id() + "." + action.name()).toList();
        if (names.isEmpty()) return "Connected " + app.id() + ", but it has no actions";
        return "Connected " + app.id() + ": " + names.size() + " actions. Try " + names.get(0)
                + ", or type help to see all of them";
    }
}
