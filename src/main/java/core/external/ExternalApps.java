package core.external;

import core.app.AppRegistry;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.function.Consumer;
import java.util.stream.Stream;

public final class ExternalApps {

    private final Path home;
    private final AppRegistry registry;
    private final TrustStore trustStore;
    private final Consent consent;
    private final Consumer<AppManifest> showTitle;
    private final Map<String, ExternalApp> loaded = new ConcurrentSkipListMap<>();

    public ExternalApps(Path home, AppRegistry registry, Consent consent, Consumer<AppManifest> showTitle) {
        this.home = home;
        this.registry = registry;
        this.consent = consent;
        this.showTitle = showTitle;
        this.trustStore = new TrustStore(home.resolve("trust.json"));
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

    public TrustStore trustStore() {
        return trustStore;
    }

    public synchronized List<ExternalApp> all() {
        return List.copyOf(loaded.values());
    }

    public synchronized List<String> reloadAll() {
        List.copyOf(loaded.keySet()).forEach(this::unload);

        List<String> problems = new ArrayList<>();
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
            return List.of("Cannot read " + appsDir() + ": " + e.getMessage());
        }

        for (Path folder : folders) {
            try {
                load(folder);
            } catch (IOException | IllegalStateException e) {
                problems.add("App '" + PlainText.singleLine(folder.getFileName().toString())
                        + "' was not loaded: " + e.getMessage());
            }
        }
        return problems;
    }

    public synchronized void reload(String id) throws IOException {
        String appId = normalize(id);
        Path folder = folderOf(appId);
        unload(appId);
        load(folder);
    }

    public synchronized Path remove(String id) throws IOException {
        String appId = normalize(id);
        Path folder = folderOf(appId);
        unload(appId);

        Path trash = home.resolve("trash");
        Files.createDirectories(trash);
        Path target = trash.resolve(appId + "-" + System.currentTimeMillis());
        Files.move(folder, target);
        trustStore.forget(appId);
        return target;
    }

    public void stopAllNow() {
        loaded.values().forEach(ExternalApp::stopNow);
    }

    private void load(Path folder) throws IOException {
        AppManifest manifest = AppManifest.load(folder);
        ExternalApp app = new ExternalApp(manifest, folder, home.resolve("data").resolve(manifest.id()),
                trustStore, consent, showTitle);
        registry.register(app);
        loaded.put(manifest.id(), app);
    }

    private void unload(String id) {
        ExternalApp app = loaded.remove(id);
        if (app == null) return;
        registry.unregister(app);
        app.close();
    }

    private Path folderOf(String id) {
        if (!id.matches("[a-z0-9][a-z0-9_-]*") || !Files.isDirectory(appsDir().resolve(id))) {
            throw new IllegalArgumentException("No external app '" + id + "' in " + appsDir());
        }
        return appsDir().resolve(id);
    }

    private static String normalize(String id) {
        return id.trim().toLowerCase(Locale.ROOT);
    }
}
