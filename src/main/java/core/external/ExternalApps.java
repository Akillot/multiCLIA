package core.external;

import core.Platform;
import core.app.AppRegistry;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.stream.Stream;

public final class ExternalApps {

    private final Path home;
    private final AppRegistry registry;
    private final TrustStore trustStore;
    private final McpConfig mcpConfig;
    private final AppUi ui;
    private final Map<String, ExternalApp> loaded = new ConcurrentSkipListMap<>();

    public ExternalApps(Path home, AppRegistry registry, AppUi ui) {
        this.home = home;
        this.registry = registry;
        this.ui = ui;
        this.trustStore = new TrustStore(home.resolve("trust.json"));
        this.mcpConfig = new McpConfig(home.resolve(McpConfig.FILE_NAME));
    }

    public static Path defaultHome() {
        String custom = System.getenv("MULTICLIA_HOME");
        Path home = custom == null || custom.isBlank()
                ? Path.of(System.getProperty("user.home"), ".multiclia")
                : Path.of(custom);
        return home.toAbsolutePath().normalize();
    }

    public Path appsDir() {
        return home.resolve("apps");
    }

    public Path mcpConfigFile() {
        return mcpConfig.file();
    }

    public TrustStore trustStore() {
        return trustStore;
    }

    public synchronized List<ExternalApp> all() {
        return List.copyOf(loaded.values());
    }

    public synchronized List<String> reloadAll() {
        List.copyOf(loaded.keySet()).forEach(this::unload);

        List<String> problems = new ArrayList<>();
        loadFolders(problems);
        loadConfig(problems);
        return problems;
    }

    public synchronized void reload(String id) throws IOException {
        String appId = normalize(id);
        Optional<Path> folder = folderOf(appId);
        if (folder.isPresent()) {
            unload(appId);
            loadFolder(folder.get());
            return;
        }
        McpConfig.Server server = serverOf(appId).orElseThrow(() -> unknown(appId));
        unload(appId);
        loadServer(server);
    }

    public synchronized ExternalApp addMcp(String id, List<String> command) throws IOException {
        String appId = normalize(id);
        if (registry.find(appId).isPresent()) {
            throw new IllegalArgumentException("'" + appId + "' is already taken. Choose another name");
        }
        McpConfig.Server server = new McpConfig.Server(appId, command, Map.of());
        mcpConfig.add(server);
        trustStore.trust(ExternalApp.Origin.config(server, mcpConfig.file(), dataDir(appId)).trustKey(),
                server.fingerprint());

        ExternalApp app = loadServer(server);
        try {
            app.actions();
            return app;
        } catch (RuntimeException e) {
            unload(appId);
            mcpConfig.remove(appId);
            trustStore.forget("mcp:" + appId);
            throw e;
        }
    }

    public synchronized String remove(String id) throws IOException {
        String appId = normalize(id);
        Optional<Path> folder = folderOf(appId);
        if (folder.isPresent()) {
            unload(appId);
            Path trash = home.resolve("trash");
            Files.createDirectories(trash);
            Path target = trash.resolve(appId + "-" + System.currentTimeMillis());
            Files.move(folder.get(), target);
            trustStore.forget(appId);
            return "Its folder is now in " + target;
        }
        if (serverOf(appId).isEmpty()) throw unknown(appId);
        unload(appId);
        mcpConfig.remove(appId);
        trustStore.forget("mcp:" + appId);
        return "It is no longer in " + mcpConfig.file();
    }

    public void stopAllNow() {
        loaded.values().forEach(ExternalApp::stopNow);
    }

    private void loadFolders(List<String> problems) {
        List<Path> folders;
        try {
            Files.createDirectories(appsDir());
            try (Stream<Path> list = Files.list(appsDir())) {
                folders = list.filter(Files::isDirectory)
                        .filter(path -> !path.getFileName().toString().startsWith("."))
                        .sorted()
                        .toList();
            }
        } catch (IOException e) {
            problems.add("Cannot read " + appsDir() + ": " + e.getMessage());
            return;
        }

        for (Path folder : folders) {
            try {
                loadFolder(folder);
            } catch (IOException | IllegalStateException e) {
                problems.add("App '" + PlainText.singleLine(folder.getFileName().toString())
                        + "' was not loaded: " + e.getMessage());
            }
        }
    }

    private void loadConfig(List<String> problems) {
        McpConfig.Loaded config;
        try {
            config = mcpConfig.read();
        } catch (IOException e) {
            problems.add("Cannot read " + mcpConfig.file() + ": " + e.getMessage());
            return;
        }
        problems.addAll(config.problems());
        for (McpConfig.Server server : config.servers()) {
            try {
                loadServer(server);
            } catch (IllegalStateException e) {
                problems.add("MCP server '" + server.id() + "' was not loaded: " + e.getMessage());
            }
        }
    }

    private void loadFolder(Path folder) throws IOException {
        AppManifest manifest = AppManifest.load(folder);
        register(new ExternalApp(manifest, ExternalApp.Origin.folder(manifest.id(), folder),
                dataDir(manifest.id()), trustStore, ui));
    }

    private ExternalApp loadServer(McpConfig.Server server) {
        List<String> command = Platform.launch(expandHome(server.command()));
        AppManifest manifest = new AppManifest(server.id(), server.id(), "",
                "MCP server: " + String.join(" ", server.command()), command);
        ExternalApp app = new ExternalApp(manifest,
                ExternalApp.Origin.config(server, mcpConfig.file(), dataDir(server.id())),
                dataDir(server.id()), trustStore, ui);
        register(app);
        return app;
    }

    private void register(ExternalApp app) {
        registry.register(app);
        loaded.put(app.id(), app);
    }

    private void unload(String id) {
        ExternalApp app = loaded.remove(id);
        if (app == null) return;
        registry.unregister(app);
        app.close();
    }

    private Path dataDir(String id) {
        return home.resolve("data").resolve(id);
    }

    private Optional<Path> folderOf(String id) {
        if (!isSafeId(id) || !Files.isDirectory(appsDir().resolve(id))) return Optional.empty();
        return Optional.of(appsDir().resolve(id));
    }

    private Optional<McpConfig.Server> serverOf(String id) throws IOException {
        if (!isSafeId(id)) return Optional.empty();
        return mcpConfig.read().servers().stream().filter(server -> server.id().equals(id)).findFirst();
    }

    private IllegalArgumentException unknown(String id) {
        return new IllegalArgumentException("No external app '" + id + "' in " + appsDir()
                + " or " + mcpConfig.file());
    }

    static List<String> expandHome(List<String> command) {
        String userHome = System.getProperty("user.home");
        List<String> expanded = new ArrayList<>();
        for (String word : command) {
            boolean startsWithHome = word.equals("~") || word.startsWith("~/") || word.startsWith("~\\");
            expanded.add(startsWithHome ? userHome + word.substring(1) : word);
        }
        return expanded;
    }

    private static boolean isSafeId(String id) {
        return id.matches("[a-z0-9][a-z0-9_-]*");
    }

    private static String normalize(String id) {
        return id.trim().toLowerCase(Locale.ROOT);
    }
}
