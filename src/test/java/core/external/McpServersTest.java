package core.external;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import core.app.AppRegistry;
import core.commands.ActionRunner;
import core.commands.InputSplitter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Timeout(60)
class McpServersTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @TempDir
    Path home;
    private final List<String> questions = new ArrayList<>();
    private AppRegistry registry;
    private ExternalApps apps;
    private ActionRunner runner;

    @BeforeEach
    void setUp() {
        registry = new AppRegistry();
        apps = new ExternalApps(home, registry, ui());
        registry.register(new AppsApp(() -> apps, (app, intro) -> {}));
        runner = new ActionRunner(registry);
    }

    @AfterEach
    void tearDown() {
        apps.stopAllNow();
    }

    private String addFake(String id) throws Exception {
        return runner.run("apps.add-mcp " + id + " " + InputSplitter.join(FakeMcpServer.command()));
    }

    private String config() throws IOException {
        return Files.readString(home.resolve(McpConfig.FILE_NAME));
    }

    private void writeConfig(Map<String, Object> servers) throws IOException {
        ObjectNode root = MAPPER.createObjectNode();
        root.set("mcpServers", MAPPER.valueToTree(servers));
        Files.writeString(home.resolve(McpConfig.FILE_NAME), MAPPER.writeValueAsString(root));
    }

    private static Map<String, Object> entry(List<String> command, Map<String, String> env) {
        return Map.of("command", command.get(0), "args", command.subList(1, command.size()), "env", env);
    }

    @Test
    void addConnectsAtOnceWithoutAsking() throws Exception {
        String answer = addFake("files");

        assertEquals("Connected files: 4 actions. Try files.echo, or type help to see all of them", answer);
        assertEquals("{\"count\":2} привет", runner.run("files.echo 2"));
        assertEquals(List.of(), questions);
        assertTrue(config().contains("\"files\""));
    }

    @Test
    void addedServerIsThereAfterRestart() throws Exception {
        addFake("files");
        apps.stopAllNow();

        ExternalApps again = new ExternalApps(home, new AppRegistry(), ui());
        assertEquals(List.of(), again.reloadAll());
        assertEquals(List.of("files"), again.all().stream().map(ExternalApp::id).toList());
        assertTrue(again.all().get(0).isFromConfig());
        again.stopAllNow();
    }

    private AppUi ui() {
        return new AppUi() {
            @Override public boolean allow(AppManifest manifest, String from, boolean changed) {
                questions.add(manifest.id() + (changed ? " changed" : " new"));
                return true;
            }
            @Override public void started(AppManifest manifest) {}
            @Override public void openPage(ExternalApp app, AppManifest manifest) {}
        };
    }

    @Test
    void serverThatDoesNotStartIsNotKept() {
        assertThrows(IllegalStateException.class,
                () -> runner.run("apps.add-mcp broken definitely-not-a-program-7f3a"));

        assertTrue(registry.find("broken").isEmpty());
        assertFalse(configHas("broken"));
    }

    private boolean configHas(String id) {
        try {
            return config().contains("\"" + id + "\"");
        } catch (IOException e) {
            return false;
        }
    }

    @Test
    void takenOrBadNamesAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> addFake("apps"));
        assertThrows(IllegalArgumentException.class, () -> addFake("Bad.Name"));
        assertFalse(configHas("apps"));
    }

    @Test
    void removeDisconnectsAndForgetsTrust() throws Exception {
        addFake("files");

        assertTrue(runner.run("apps.remove files").contains("no longer in"));

        assertTrue(registry.find("files").isEmpty());
        assertFalse(configHas("files"));
        writeConfig(Map.of("files", entry(FakeMcpServer.command(), Map.of())));
        apps.reloadAll();
        runner.run("files.echo 1");
        assertEquals(List.of("files new"), questions);
    }

    @Test
    void serverWrittenByHandAsksOnceAndAgainWhenChanged() throws Exception {
        writeConfig(Map.of("files", entry(FakeMcpServer.command(), Map.of())));
        assertEquals(List.of(), apps.reloadAll());

        runner.run("files.echo 1");
        runner.run("files.echo 2");
        assertEquals(List.of("files new"), questions);

        writeConfig(Map.of("files", entry(FakeMcpServer.command("extra"), Map.of())));
        apps.reloadAll();
        runner.run("files.echo 3");
        assertEquals(List.of("files new", "files changed"), questions);
    }

    @Test
    void envFromConfigReachesTheServer() throws Exception {
        writeConfig(Map.of("files", entry(FakeMcpServer.command(), Map.of("MY_TOKEN", "secret"))));
        apps.reloadAll();

        assertTrue(List.of(runner.run("files.env").split(",")).contains("MY_TOKEN"));
    }

    @Test
    void brokenEntriesAreReportedAndOthersStillLoad() throws Exception {
        writeConfig(Map.of(
                "remote", Map.of("url", "https://example.com/mcp"),
                "nocommand", Map.of("args", List.of("x")),
                "files", entry(FakeMcpServer.command(), Map.of())));

        List<String> problems = apps.reloadAll();

        assertEquals(2, problems.size(), problems.toString());
        assertTrue(problems.stream().anyMatch(p -> p.contains("'remote'") && p.contains("url")), problems.toString());
        assertTrue(problems.stream().anyMatch(p -> p.contains("'nocommand'") && p.contains("'command'")), problems.toString());
        assertEquals(List.of("files"), apps.all().stream().map(ExternalApp::id).toList());
    }

    @Test
    void sameNameAsFolderAppIsReported() throws Exception {
        FakeMcpServer.install(home, "files");
        writeConfig(Map.of("files", entry(FakeMcpServer.command(), Map.of())));

        List<String> problems = apps.reloadAll();

        assertEquals(1, problems.size(), problems.toString());
        assertTrue(problems.get(0).contains("already taken"), problems.get(0));
    }

    @Test
    void invalidJsonIsReportedNotThrown() throws Exception {
        Files.writeString(home.resolve(McpConfig.FILE_NAME), "{ not json");

        List<String> problems = apps.reloadAll();

        assertEquals(1, problems.size());
        assertTrue(problems.get(0).contains("not valid JSON"), problems.get(0));
    }

    @Test
    void tildeMeansHomeFolder() {
        String userHome = System.getProperty("user.home");

        assertEquals(List.of("npx", userHome + "/Desktop", "a~b", userHome),
                ExternalApps.expandHome(List.of("npx", "~/Desktop", "a~b", "~")));
    }

    @Test
    void toolsChangeThingsUnlessTheyCallThemselvesReadOnly() throws Exception {
        addFake("files");

        core.app.App app = registry.find("files").orElseThrow();
        java.util.Map<String, Boolean> changes = new java.util.HashMap<>();
        app.actions().forEach(action -> changes.put(action.name(), action.changes()));

        assertEquals(true, changes.get("echo"));
        assertEquals(false, changes.get("env"));
    }
}
