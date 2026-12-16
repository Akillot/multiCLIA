package tools.files;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileSystems;
import java.nio.file.FileVisitOption;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.PriorityQueue;
import java.util.stream.Stream;

final class FileTools {

    static final int MAX_LIST = 200;
    static final int MAX_FOUND = 100;
    static final int MAX_DEPTH = 12;
    static final int MAX_VISITED = 200_000;
    static final int MAX_TEXT = 20_000;
    static final int LARGEST_COUNT = 10;
    private static final int READ_LIMIT = 1_000_000;

    private FileTools() {}

    static Path resolve(String path) {
        if (path == null || path.isBlank()) return Path.of("").toAbsolutePath();
        boolean fromHome = path.equals("~") || path.startsWith("~/") || path.startsWith("~\\");
        Path resolved = fromHome ? Path.of(System.getProperty("user.home") + path.substring(1)) : Path.of(path);
        return resolved.toAbsolutePath().normalize();
    }

    static String list(Path folder) throws IOException {
        requireFolder(folder);
        List<Path> entries;
        try (Stream<Path> stream = Files.list(folder)) {
            entries = stream.sorted(Comparator.comparing((Path p) -> !Files.isDirectory(p))
                    .thenComparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT))).toList();
        } catch (AccessDeniedException e) {
            throw new IOException("No permission to open " + folder);
        }
        if (entries.isEmpty()) return folder + " is empty";
        List<String> lines = new ArrayList<>();
        lines.add(folder + " (" + entries.size() + (entries.size() == 1 ? " item):" : " items):"));
        for (Path entry : entries.subList(0, Math.min(MAX_LIST, entries.size()))) {
            String name = entry.getFileName().toString();
            if (Files.isDirectory(entry)) lines.add("  " + name + "/");
            else lines.add("  " + name + "  " + human(sizeOf(entry)));
        }
        if (entries.size() > MAX_LIST) lines.add("  … and " + (entries.size() - MAX_LIST) + " more");
        return String.join("\n", lines);
    }

    static String find(String pattern, Path folder) throws IOException {
        requireFolder(folder);
        String glob = pattern.contains("*") || pattern.contains("?") ? pattern : "*" + pattern + "*";
        PathMatcher matcher = FileSystems.getDefault().getPathMatcher("glob:" + glob.toLowerCase(Locale.ROOT));
        List<String> found = new ArrayList<>();
        boolean[] more = {false};
        walk(folder, (file, attributes) -> {
            Path name = Path.of(file.getFileName().toString().toLowerCase(Locale.ROOT));
            if (!matcher.matches(name)) return true;
            if (found.size() == MAX_FOUND) {
                more[0] = true;
                return false;
            }
            found.add(folder.relativize(file).toString());
            return true;
        });
        if (found.isEmpty()) return "No files matching '" + pattern + "' in " + folder;
        found.sort(String.CASE_INSENSITIVE_ORDER);
        List<String> lines = new ArrayList<>();
        lines.add("Files matching '" + pattern + "' in " + folder + ":");
        found.forEach(path -> lines.add("  " + path));
        if (more[0]) lines.add("  … stopped at " + MAX_FOUND + " files, narrow the pattern");
        return String.join("\n", lines);
    }

    static String largest(Path folder) throws IOException {
        requireFolder(folder);
        record Sized(Path path, long size) {}
        PriorityQueue<Sized> top = new PriorityQueue<>(Comparator.comparingLong(Sized::size));
        boolean stopped = walk(folder, (file, attributes) -> {
            top.add(new Sized(file, attributes.size()));
            if (top.size() > LARGEST_COUNT) top.poll();
            return true;
        });
        if (top.isEmpty()) return "No files in " + folder;
        List<Sized> sorted = new ArrayList<>(top);
        sorted.sort(Comparator.comparingLong(Sized::size).reversed());
        List<String> lines = new ArrayList<>();
        lines.add("Largest files in " + folder + ":");
        for (Sized sized : sorted) {
            lines.add("  " + String.format(Locale.ROOT, "%9s", human(sized.size())) + "  " + folder.relativize(sized.path()));
        }
        if (stopped) lines.add("  … looked at the first " + MAX_VISITED + " files only");
        return String.join("\n", lines);
    }

    static String read(Path file) throws IOException {
        if (Files.isDirectory(file)) throw new IOException(file + " is a folder. Use files.list");
        byte[] bytes;
        try (InputStream in = Files.newInputStream(file)) {
            bytes = in.readNBytes(READ_LIMIT);
        } catch (NoSuchFileException e) {
            throw new IOException("No file " + file);
        } catch (AccessDeniedException e) {
            throw new IOException("No permission to read " + file);
        }
        if (isBinary(bytes)) throw new IOException(file.getFileName() + " is not a text file");
        String text = new String(bytes, StandardCharsets.UTF_8);
        long size = sizeOf(file);
        if (text.length() > MAX_TEXT) {
            return text.substring(0, MAX_TEXT) + "\n… (cut, the file has " + human(size) + ")";
        }
        return size > READ_LIMIT ? text + "\n… (cut, the file has " + human(size) + ")" : text.stripTrailing();
    }

    static String write(Path file, String text) throws IOException {
        requireParent(file);
        try {
            Files.writeString(file, withNewline(text), StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
        } catch (FileAlreadyExistsException e) {
            throw new IOException(file + " already exists. Use files.append to add to it");
        }
        return "Saved " + file + " (" + human(sizeOf(file)) + ")";
    }

    static String append(Path file, String text) throws IOException {
        requireParent(file);
        if (Files.isDirectory(file)) throw new IOException(file + " is a folder");
        boolean existed = Files.exists(file);
        String prefix = existed && Files.size(file) > 0 && !endsWithNewline(file) ? "\n" : "";
        Files.writeString(file, prefix + withNewline(text), StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        return (existed ? "Added to " : "Created ") + file + " (" + human(sizeOf(file)) + ")";
    }

    static String human(long bytes) {
        if (bytes < 1024) return bytes + " B";
        String[] units = {"KB", "MB", "GB", "TB"};
        double value = bytes;
        int unit = -1;
        while (value >= 1024 && unit < units.length - 1) {
            value /= 1024;
            unit++;
        }
        return String.format(Locale.ROOT, value < 10 ? "%.1f %s" : "%.0f %s", value, units[unit]);
    }

    static boolean isBinary(byte[] bytes) {
        int length = Math.min(bytes.length, 8000);
        for (int i = 0; i < length; i++) if (bytes[i] == 0) return true;
        try {
            StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes, 0, cutAtCharBoundary(bytes, length)));
            return false;
        } catch (CharacterCodingException e) {
            return true;
        }
    }

    private static int cutAtCharBoundary(byte[] bytes, int length) {
        int end = length;
        while (end > 0 && end < bytes.length && (bytes[end] & 0xC0) == 0x80) end--;
        return end;
    }

    private interface Visitor {
        boolean visit(Path file, BasicFileAttributes attributes);
    }

    private static boolean walk(Path folder, Visitor visitor) throws IOException {
        int[] visited = {0};
        boolean[] stopped = {false};
        Files.walkFileTree(folder, EnumSet.noneOf(FileVisitOption.class), MAX_DEPTH, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                boolean hidden = !dir.equals(folder) && dir.getFileName().toString().startsWith(".");
                return hidden ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                if (!attrs.isRegularFile()) return FileVisitResult.CONTINUE;
                if (++visited[0] > MAX_VISITED) {
                    stopped[0] = true;
                    return FileVisitResult.TERMINATE;
                }
                return visitor.visit(file, attrs) ? FileVisitResult.CONTINUE : FileVisitResult.TERMINATE;
            }

            @Override
            public FileVisitResult visitFileFailed(Path file, IOException e) {
                return FileVisitResult.CONTINUE;
            }
        });
        return stopped[0];
    }

    private static void requireFolder(Path folder) throws IOException {
        if (!Files.exists(folder)) throw new IOException("No folder " + folder);
        if (!Files.isDirectory(folder)) throw new IOException(folder + " is a file, not a folder");
    }

    private static void requireParent(Path file) throws IOException {
        Path parent = file.getParent();
        if (parent == null || !Files.isDirectory(parent)) throw new IOException("No folder " + parent);
    }

    private static long sizeOf(Path file) {
        try {
            return Files.size(file);
        } catch (IOException e) {
            return 0;
        }
    }

    private static String withNewline(String text) {
        return text.endsWith("\n") ? text : text + "\n";
    }

    private static boolean endsWithNewline(Path file) throws IOException {
        try (var channel = Files.newByteChannel(file)) {
            channel.position(channel.size() - 1);
            ByteBuffer last = ByteBuffer.allocate(1);
            channel.read(last);
            return last.get(0) == '\n';
        }
    }
}
