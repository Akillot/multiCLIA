package core.external;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Stream;

public final class TrustStore {

    public enum Status { TRUSTED, NEW, CHANGED }

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String TRUST_ALL = "trustAllApps";
    private static final String APPS = "apps";

    private final Path file;

    public TrustStore(Path file) {
        this.file = file;
    }

    public synchronized Status status(String appId, String fingerprint) throws IOException {
        ObjectNode root = read();
        if (root.path(TRUST_ALL).asBoolean(false)) return Status.TRUSTED;

        JsonNode saved = root.path(APPS).path(appId);
        if (!saved.isTextual()) return Status.NEW;
        return saved.asText().equals(fingerprint) ? Status.TRUSTED : Status.CHANGED;
    }

    public synchronized void trust(String appId, String fingerprint) throws IOException {
        ObjectNode root = read();
        root.withObject("/" + APPS).put(appId, fingerprint);
        write(root);
    }

    public synchronized void forget(String appId) throws IOException {
        ObjectNode root = read();
        root.withObject("/" + APPS).remove(appId);
        write(root);
    }

    public synchronized boolean trustsAll() throws IOException {
        return read().path(TRUST_ALL).asBoolean(false);
    }

    public synchronized void setTrustAll(boolean trustAll) throws IOException {
        ObjectNode root = read();
        root.put(TRUST_ALL, trustAll);
        write(root);
    }

    public static String fingerprint(Path appDir) throws IOException {
        MessageDigest digest = sha256();
        List<Path> paths;
        try (Stream<Path> walk = Files.walk(appDir)) {
            paths = walk.filter(path -> !Files.isDirectory(path) || Files.isSymbolicLink(path))
                    .filter(path -> !path.getFileName().toString().equals(".DS_Store"))
                    .sorted().toList();
        }

        for (Path path : paths) {
            addField(digest, appDir.relativize(path).toString());
            if (Files.isSymbolicLink(path)) {
                addField(digest, "link");
                addField(digest, Files.readSymbolicLink(path).toString());
            } else if (Files.isRegularFile(path)) {
                addField(digest, "file");
                addField(digest, fileHash(path));
            } else {
                addField(digest, "other");
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static void addField(MessageDigest digest, String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        digest.update(ByteBuffer.allocate(Integer.BYTES).putInt(bytes.length).array());
        digest.update(bytes);
    }

    private static String fileHash(Path path) throws IOException {
        MessageDigest digest = sha256();
        byte[] buffer = new byte[8192];
        try (InputStream in = Files.newInputStream(path)) {
            for (int read = in.read(buffer); read != -1; read = in.read(buffer)) {
                digest.update(buffer, 0, read);
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available in this JVM", e);
        }
    }

    private ObjectNode read() throws IOException {
        if (!Files.exists(file)) return MAPPER.createObjectNode();
        try {
            if (MAPPER.readTree(Files.readString(file)) instanceof ObjectNode root
                    && (root.path(APPS).isMissingNode() || root.path(APPS).isObject())) {
                return root;
            }
        } catch (JsonProcessingException e) {
            throw new IOException(file + " is not valid JSON. Fix or delete it", e);
        }
        throw new IOException(file + " has an unexpected format. Fix or delete it");
    }

    private void write(ObjectNode root) throws IOException {
        Files.createDirectories(file.getParent());
        Path temp = Files.createTempFile(file.getParent(), "trust", ".tmp");
        try {
            Files.writeString(temp, MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(root));
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
