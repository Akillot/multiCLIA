package core.external;

import core.app.Action;
import core.app.App;
import core.app.Args;
import core.app.Param;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import static java.lang.System.out;

public final class AppsApp implements App {

    private final Supplier<ExternalApps> externalApps;

    public AppsApp(Supplier<ExternalApps> externalApps) {
        this.externalApps = externalApps;
    }

    @Override public String id() { return "apps"; }
    @Override public String name() { return "Apps"; }
    @Override public String description() { return "Manage external apps"; }

    @Override
    public List<Action> actions() {
        return List.of(
                new Action("list", "List external apps", List.of(), args -> list()),
                new Action("reload", "Reload one app or all of them",
                        List.of(Param.optional("id", "App id")), this::reload),
                new Action("remove", "Move an app to the trash folder",
                        List.of(Param.required("id", "App id")), this::remove));
    }

    @Override
    public void run() {
        out.println();
        out.println(list());
        out.println();
        out.println("apps list | apps reload [id] | apps remove <id>");
        out.println();
    }

    private String list() {
        ExternalApps apps = externalApps.get();
        if (apps.all().isEmpty()) {
            return "No external apps yet. Put an app folder into " + apps.appsDir() + " and type apps reload";
        }

        List<String> lines = new ArrayList<>();
        lines.add("External apps in " + apps.appsDir() + ":");
        for (ExternalApp app : apps.all()) {
            lines.add("  " + app.id() + " " + app.version()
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
        return "Removed " + id + ". Its folder is now in " + externalApps.get().remove(id);
    }
}
