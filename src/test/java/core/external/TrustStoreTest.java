package core.external;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static core.external.TrustStore.Status.CHANGED;
import static core.external.TrustStore.Status.NEW;
import static core.external.TrustStore.Status.TRUSTED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TrustStoreTest {

    @TempDir
    Path dir;
    private Path file;

    @BeforeEach
    void setUp() {
        file = dir.resolve("home").resolve("trust.json");
    }

    @Test
    void nothingIsTrustedByDefault() throws IOException {
        TrustStore store = new TrustStore(file);

        assertEquals(NEW, store.status("dice", "aaa"));
        assertFalse(store.trustsAll());
    }

    @Test
    void trustIsSavedForExactFilesOnly() throws IOException {
        new TrustStore(file).trust("dice", "aaa");

        TrustStore reopened = new TrustStore(file);
        assertEquals(TRUSTED, reopened.status("dice", "aaa"));
        assertEquals(CHANGED, reopened.status("dice", "bbb"));
        assertEquals(NEW, reopened.status("other", "aaa"));
    }

    @Test
    void trustAllCanBeTurnedOnAndOff() throws IOException {
        TrustStore store = new TrustStore(file);
        store.trust("dice", "aaa");

        store.setTrustAll(true);
        assertEquals(TRUSTED, store.status("other", "x"));

        store.setTrustAll(false);
        assertEquals(NEW, store.status("other", "x"));
        assertEquals(TRUSTED, store.status("dice", "aaa"));
    }

    @Test
    void forgottenAppIsNewAgain() throws IOException {
        TrustStore store = new TrustStore(file);
        store.trust("dice", "aaa");
        store.forget("dice");

        assertEquals(NEW, store.status("dice", "aaa"));
    }

    @Test
    void brokenFileTrustsNobodyAndIsNotOverwritten() throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, "{broken");
        TrustStore store = new TrustStore(file);

        assertThrows(IOException.class, () -> store.status("dice", "aaa"));
        assertThrows(IOException.class, () -> store.trust("dice", "aaa"));
        assertEquals("{broken", Files.readString(file));
    }

    @Test
    void fingerprintChangesWithContentNamesAndNewFiles() throws IOException {
        Path app = Files.createDirectories(dir.resolve("app").resolve("lib")).getParent();
        Files.writeString(app.resolve("lib").resolve("a.py"), "one");
        String original = TrustStore.fingerprint(app);
        assertEquals(original, TrustStore.fingerprint(app));

        Files.writeString(app.resolve("lib").resolve("a.py"), "two");
        assertNotEquals(original, TrustStore.fingerprint(app));

        Files.writeString(app.resolve("lib").resolve("a.py"), "one");
        assertEquals(original, TrustStore.fingerprint(app));

        Files.writeString(app.resolve("b.py"), "");
        assertNotEquals(original, TrustStore.fingerprint(app));

        Files.delete(app.resolve("b.py"));
        Files.move(app.resolve("lib").resolve("a.py"), app.resolve("lib").resolve("c.py"));
        assertNotEquals(original, TrustStore.fingerprint(app));
    }
}
