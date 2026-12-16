package core.external;

import core.app.App;
import core.app.AppRegistry;
import core.commands.ActionRunner;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Timeout(60)
class ExternalAppsTest {

    @TempDir
    Path home;
    private final List<String> questions = new ArrayList<>();
    private final List<String> titles = new ArrayList<>();
    private final List<String> pages = new ArrayList<>();
    private boolean answer = true;
    private AppRegistry registry;
    private ExternalApps apps;
    private ActionRunner runner;

    @BeforeEach
    void setUp() {
        registry = new AppRegistry();
        apps = new ExternalApps(home, registry, new FakeUi());
        registry.register(new AppsApp(() -> apps, (app, intro) -> pages.add(app.id() + ": " + intro.get())));
        runner = new ActionRunner(registry);
    }

    @AfterEach
    void tearDown() {
        apps.stopAllNow();
    }

    @Test
    void loadingDoesNotStartOrAsk() throws Exception {
        FakeMcpServer.install(home, "fake");

        assertEquals(List.of(), apps.reloadAll());
        assertTrue(registry.find("fake").isPresent());
        assertFalse(apps.all().get(0).isRunning());
        assertEquals(List.of(), questions);
    }

    @Test
    void runsActionWithTypedArgumentsAndCleansOutput() throws Exception {
        load("fake");

        assertEquals("{\"note\":\"a b\",\"count\":3} привет", runner.run("fake.echo 3 \"a b\""));
        assertEquals("{\"count\":3} привет", runner.run("FAKE.echo 3"));
    }

    @Test
    void wrongArgumentTypeIsNamedBeforeTheCall() throws Exception {
        load("fake");

        String message = assertThrows(IllegalArgumentException.class, () -> runner.run("fake.echo three")).getMessage();
        assertTrue(message.contains("'count'") && message.contains("integer") && message.contains("'three'"), message);
    }

    @Test
    void toolsBecomeActionsWithRequiredParamsFirst() throws Exception {
        App app = load("fake");

        assertEquals(List.of("fake.echo <count> [note]", "fake.fail", "fake.die", "fake.env"),
                app.actions().stream().map(action -> ActionRunner.usage(app, action)).toList());
        assertEquals("Echo arguments", app.actions().get(0).description());
    }

    @Test
    void toolErrorBecomesException() throws Exception {
        load("fake");

        assertEquals("it failed", assertThrows(IllegalStateException.class, () -> runner.run("fake.fail")).getMessage());
    }

    @Test
    void appIsStartedAgainAfterItDies() throws Exception {
        load("fake");

        String message = assertThrows(IOException.class, () -> runner.run("fake.die")).getMessage();
        assertTrue(message.contains("fatal error"), message);
        assertEquals("{\"count\":1} привет", runner.run("fake.echo 1"));
    }

    @Test
    void appDoesNotSeeOtherEnvironmentVariables() throws Exception {
        load("fake");

        Set<String> addedByOurs = Set.of("MULTICLIA_DATA_DIR", "PYTHONDONTWRITEBYTECODE");
        Set<String> addedBySystem = Set.of("__CF_USER_TEXT_ENCODING", "SYSTEMROOT");
        List<String> seen = Arrays.asList(runner.run("fake.env").split(","));

        assertTrue(seen.contains("MULTICLIA_DATA_DIR"));
        for (String name : seen) {
            String upper = name.toUpperCase(Locale.ROOT);
            boolean expected = ExternalApp.isPassed(name) || addedByOurs.contains(name)
                    || addedBySystem.contains(upper) || upper.startsWith("JAVA_MAIN_CLASS_");
            assertTrue(expected, name + " leaked to the app: " + seen);
        }
        assertTrue(Files.isDirectory(home.resolve("data").resolve("fake")));
    }

    @Test
    void environmentNamesAreMatchedIgnoringCase() {
        assertTrue(ExternalApp.isPassed("Path"));
        assertTrue(ExternalApp.isPassed("PATH"));
        assertTrue(ExternalApp.isPassed("SystemRoot"));
        assertTrue(ExternalApp.isPassed("TEMP"));
        assertFalse(ExternalApp.isPassed("OPENAI_API_KEY"));
        assertFalse(ExternalApp.isPassed("AWS_SECRET_ACCESS_KEY"));
    }

    @Test
    void asksOnceAndAgainWhenFilesChange() throws Exception {
        load("fake");
        runner.run("fake.echo 1");
        runner.run("fake.echo 2");
        assertEquals(List.of("fake new"), questions);

        runner.run("apps.reload fake");
        runner.run("fake.echo 3");
        assertEquals(List.of("fake new"), questions);

        Files.writeString(home.resolve("apps/fake/extra.py"), "print()");
        runner.run("apps.reload fake");
        runner.run("fake.echo 4");
        assertEquals(List.of("fake new", "fake changed"), questions);
    }

    @Test
    void refusedAppDoesNotStartAndIsAskedAgainNextTime() throws Exception {
        answer = false;
        load("fake");

        assertThrows(IllegalStateException.class, () -> runner.run("fake.echo 1"));
        assertFalse(apps.all().get(0).isRunning());
        assertThrows(IllegalStateException.class, () -> runner.run("fake.echo 1"));
        assertEquals(List.of("fake new", "fake new"), questions);
    }

    @Test
    void titleIsShownOnceWhenAppStarts() throws Exception {
        load("fake");
        assertEquals(List.of(), titles);

        runner.run("fake.echo 1");
        runner.run("fake.echo 2");
        assertEquals(List.of("Fake"), titles);
    }

    @Test
    void titleIsNotShownWhenAppIsRefused() throws Exception {
        answer = false;
        load("fake");

        assertThrows(IllegalStateException.class, () -> runner.run("fake.echo 1"));
        assertEquals(List.of(), titles);
    }

    @Test
    void openingTheAppStartsItAndOpensItsPage() throws Exception {
        App app = load("fake");

        app.run();

        assertTrue(apps.all().get(0).isRunning());
        assertEquals(List.of("fake page"), pages);
    }

    @Test
    void refusedAppDoesNotOpenItsPage() throws Exception {
        answer = false;
        App app = load("fake");

        assertThrows(IllegalStateException.class, app::run);
        assertEquals(List.of(), pages);
    }

    @Test
    void appsPageShowsInstalledApps() throws Exception {
        load("fake");

        registry.find("apps").orElseThrow().run();

        assertEquals(1, pages.size());
        assertTrue(pages.get(0).contains("fake 1.2.3 - Test app"), pages.get(0));
    }

    @Test
    void trustAllSkipsTheQuestion() throws Exception {
        load("fake");
        apps.trustStore().setTrustAll(true);

        runner.run("fake.echo 1");

        assertEquals(List.of(), questions);
    }

    @Test
    void brokenAppsAreReportedAndDoNotBlockOthers() throws Exception {
        FakeMcpServer.install(home, "apps");
        FakeMcpServer.install(home, "good");
        Files.createDirectories(home.resolve("apps/empty"));

        List<String> problems = apps.reloadAll();

        assertEquals(2, problems.size());
        assertTrue(problems.get(0).contains("'apps'") && problems.get(0).contains("already taken"), problems.get(0));
        assertTrue(problems.get(1).contains("'empty'") && problems.get(1).contains("manifest.json"), problems.get(1));
        assertEquals(List.of("good"), apps.all().stream().map(ExternalApp::id).toList());
        assertSame(AppsApp.class, registry.find("apps").orElseThrow().getClass());
    }

    @Test
    void removeMovesFolderToTrashAndForgetsTrust() throws Exception {
        load("fake");
        runner.run("fake.echo 1");

        runner.run("apps.remove fake");

        assertTrue(registry.find("fake").isEmpty());
        assertFalse(Files.exists(home.resolve("apps/fake")));
        try (var trash = Files.list(home.resolve("trash"))) {
            assertTrue(Files.exists(trash.findFirst().orElseThrow().resolve("manifest.json")));
        }

        load("fake");
        runner.run("fake.echo 1");
        assertEquals(List.of("fake new", "fake new"), questions);
    }

    @Test
    void removeAndReloadRejectUnknownOrUnsafeIds() throws Exception {
        load("fake");

        for (String id : List.of("nope", "..", "../apps/fake", ".")) {
            assertThrows(IllegalArgumentException.class, () -> apps.remove(id), id);
            assertThrows(IllegalArgumentException.class, () -> apps.reload(id), id);
        }
        assertTrue(Files.exists(home.resolve("apps/fake")));
    }

    private App load(String id) throws IOException {
        FakeMcpServer.install(home, id);
        assertEquals(List.of(), apps.reloadAll());
        return registry.find(id).orElseThrow();
    }

    private class FakeUi implements AppUi {
        @Override
        public boolean allow(AppManifest manifest, String from, boolean changed) {
            questions.add(manifest.id() + (changed ? " changed" : " new"));
            return answer;
        }

        @Override
        public void started(AppManifest manifest) {
            titles.add(manifest.name());
        }

        @Override
        public void openPage(ExternalApp app, AppManifest manifest) {
            pages.add(manifest.id() + " page");
        }
    }
}
