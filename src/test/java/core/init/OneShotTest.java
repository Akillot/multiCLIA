package core.init;

import core.app.Action;
import core.app.App;
import core.app.AppRegistry;
import core.app.Param;
import core.commands.ActionRunner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OneShotTest {

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();
    private ActionRunner runner;

    @BeforeEach
    void setUp() {
        AppRegistry registry = new AppRegistry();
        registry.register(new DemoApp());
        runner = new ActionRunner(registry);
    }

    private int run(String... args) {
        return OneShot.run(List.of(args), runner,
                new PrintStream(out, true, StandardCharsets.UTF_8), new PrintStream(err, true, StandardCharsets.UTF_8));
    }

    private String out() {
        return out.toString(StandardCharsets.UTF_8);
    }

    private String err() {
        return err.toString(StandardCharsets.UTF_8);
    }

    @Test
    void printsResultAndSucceeds() {
        int code = run("demo.echo", "hi");

        assertEquals(0, code);
        assertEquals("hi" + System.lineSeparator(), out());
        assertEquals("", err());
    }

    @Test
    void argumentWithSpacesStaysOneArgument() {
        run("demo.echo", "two words");

        assertEquals("two words" + System.lineSeparator(), out());
    }

    @Test
    void quotesFromTheShellReachTheAction() {
        run("demo.echo", "say \"hi\" & more");

        assertEquals("say \"hi\" & more" + System.lineSeparator(), out());
    }

    @Test
    void failedActionGoesToErrorStreamWithCodeOne() {
        int code = run("demo.fail");

        assertEquals(1, code);
        assertEquals("", out());
        assertTrue(err().contains("no network"), err());
    }

    @Test
    void missingArgumentIsAnError() {
        int code = run("demo.echo");

        assertEquals(1, code);
        assertTrue(err().contains("demo.echo <text>"), err());
    }

    @Test
    void notAnActionShowsUsageWithCodeTwo() {
        int code = run("hello");

        assertEquals(2, code);
        assertEquals("", out());
        assertTrue(err().contains("Usage:"), err());
    }

    @Test
    void versionAndHelpGoToOutput() {
        assertEquals(0, run("--version"));
        assertTrue(out().startsWith("MultiCLIA "), out());

        assertEquals(0, run("--help"));
        assertTrue(out().contains("Usage:"), out());
    }

    @Test
    void whatTheActionPrintsItselfGoesToErrorStream() {
        PrintStream before = System.out;

        run("demo.noisy");

        assertEquals("result" + System.lineSeparator(), out());
        assertTrue(err().contains("starting"), err());
        assertSame(before, System.out);
    }

    private static class DemoApp implements App {
        @Override public String id() { return "demo"; }
        @Override public String name() { return "Demo"; }
        @Override public String description() { return "Test app"; }
        @Override public void run() {}

        @Override
        public List<Action> actions() {
            return List.of(
                    new Action("echo", "Echo", List.of(Param.required("text", "Text")), args -> args.require("text")),
                    new Action("fail", "Fails", List.of(), args -> {
                        throw new IOException("no network");
                    }),
                    new Action("noisy", "Prints", List.of(), args -> {
                        System.out.println("starting");
                        return "result";
                    }));
        }
    }
}
