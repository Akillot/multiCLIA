package core.commands;

import core.app.Action;
import core.app.App;
import core.app.Param;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BuiltInActionsTest {

    private final ActionRunner runner = new ActionRunner(CommandHandler.createRegistry());

    @Test
    void listsAllBuiltInActions() {
        List<String> usages = new ArrayList<>();
        for (App app : CommandHandler.TOOLS) {
            app.actions().forEach(action -> usages.add(ActionRunner.usage(app, action)));
        }

        assertEquals(List.of(
                "time.now [zone]",
                "time.calendar [month]",
                "network.ip",
                "network.ports",
                "network.ping <host>",
                "network.trace <host>",
                "network.dns <host>",
                "network.interfaces",
                "network.stats",
                "network.http <url>",
                "crypto.hash <text>",
                "crypto.password <length> <level>",
                "ai.ask <prompt...>",
                "ai.do <task...>",
                "ai.add <name> <command...>",
                "ai.use <name>",
                "ai.remove <name>",
                "ai.list",
                "qr.make <text...>",
                "weather.city <city>",
                "banner.draw <text>",
                "translate.text <text> <lang>",
                "files.list [folder]",
                "files.find <pattern> [folder]",
                "files.largest [folder]",
                "files.read <file>",
                "files.write <file> <text...>",
                "files.append <file> <text...>",
                "clipboard.paste",
                "clipboard.copy <text...>",
                "notes.list",
                "notes.search <text...>",
                "notes.add <text...>",
                "notes.remove <number>",
                "notify.send <text...>",
                "notify.remind <in> <text...>",
                "web.read <url>",
                "calc.eval <expression...>",
                "calc.convert <value> <from> <to>"), usages);
    }

    @Test
    void actionNamesAreUniqueAndCallable() {
        Set<String> names = new HashSet<>();
        for (App app : CommandHandler.TOOLS) {
            for (Action action : app.actions()) {
                String fullName = app.id() + "." + action.name();
                assertTrue(ActionRunner.isActionCall(fullName), fullName);
                assertTrue(names.add(fullName.toLowerCase(Locale.ROOT)), fullName + " is declared twice");
            }
        }
    }

    @Test
    void requiredParamsComeBeforeOptionalOnes() {
        for (App app : CommandHandler.TOOLS) {
            for (Action action : app.actions()) {
                boolean optionalSeen = false;
                for (Param param : action.params()) {
                    assertFalse(optionalSeen && param.isRequired(), ActionRunner.usage(app, action));
                    optionalSeen |= !param.isRequired();
                }
            }
        }
    }

    @Test
    void hashOfQuotedText() throws Exception {
        assertEquals("b94d27b9934d3e08a52e52d7da7dabfac484efe37a5380ee9088f7ace2efcde9",
                runner.run("crypto.hash \"hello world\""));
    }

    @Test
    void passwordHasRequestedLengthAndLevel() throws Exception {
        assertTrue(runner.run("crypto.password 12 light").matches("[a-z]{12}"));
    }

    @Test
    void passwordErrorsNameTheBadValue() {
        assertTrue(errorOf("crypto.password twelve strong").contains("'twelve'"));
        assertTrue(errorOf("crypto.password 12 huge").contains("'huge'"));
        assertTrue(errorOf("crypto.password 81 strong").contains("81"));
    }

    @Test
    void timeNowUsesRequestedZone() throws Exception {
        assertTrue(runner.run("time.now Asia/Tokyo").endsWith("UTC+09:00"));
        assertTrue(runner.run("time.now").matches("\\d{2}-\\d{2}-\\d{4} \\d{2}:\\d{2} UTC.+"));
        assertTrue(errorOf("time.now Mars/Base").contains("'Mars/Base'"));
    }

    @Test
    void bannerIsMultilineAndWithoutColors() throws Exception {
        String banner = runner.run("banner.draw hi");
        assertTrue(banner.startsWith("╔") && banner.endsWith("╝"));
        assertFalse(banner.contains("\033"));
    }

    private String errorOf(String line) {
        return assertThrows(IllegalArgumentException.class, () -> runner.run(line)).getMessage();
    }
}
