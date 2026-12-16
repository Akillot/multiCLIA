package tools.notes;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

public final class Notes {

    public static final String FILE_NAME = "notes.json";
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    record Note(String time, String text) {}

    private final Path file;
    private final Supplier<LocalDateTime> clock;

    public Notes(Path file, Supplier<LocalDateTime> clock) {
        this.file = file;
        this.clock = clock;
    }

    public Path file() {
        return file;
    }

    synchronized String add(String text) throws IOException {
        String clean = text.strip();
        if (clean.isEmpty()) throw new IllegalArgumentException("The note is empty");
        List<Note> notes = read();
        notes.add(new Note(clock.get().format(TIME), clean));
        write(notes);
        return "Saved note " + notes.size();
    }

    synchronized String list() throws IOException {
        List<Note> notes = read();
        if (notes.isEmpty()) return "No notes yet. Add one with notes.add <text>";
        return format(notes, null);
    }

    synchronized String search(String query) throws IOException {
        String needle = query.strip().toLowerCase(Locale.ROOT);
        List<Note> notes = read();
        String found = format(notes, needle);
        return found.isEmpty() ? "No notes with '" + query.strip() + "'" : found;
    }

    synchronized String remove(int number) throws IOException {
        List<Note> notes = read();
        if (number < 1 || number > notes.size()) {
            throw new IllegalArgumentException(notes.isEmpty() ? "There are no notes"
                    : "No note " + number + ", there are notes 1 to " + notes.size());
        }
        Note removed = notes.remove(number - 1);
        write(notes);
        String preview = removed.text().lines().findFirst().orElse("");
        if (preview.length() > 40) preview = preview.substring(0, 40) + "…";
        return "Removed note " + number + ": " + preview;
    }

    private static String format(List<Note> notes, String needle) {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < notes.size(); i++) {
            Note note = notes.get(i);
            if (needle != null && !note.text().toLowerCase(Locale.ROOT).contains(needle)) continue;
            List<String> text = note.text().lines().toList();
            lines.add((i + 1) + ". " + note.time() + "  " + text.get(0));
            String indent = " ".repeat(String.valueOf(i + 1).length() + 2);
            text.subList(1, text.size()).forEach(line -> lines.add(indent + line));
        }
        return String.join("\n", lines);
    }

    private List<Note> read() throws IOException {
        List<Note> notes = new ArrayList<>();
        if (!Files.exists(file)) return notes;
        JsonNode root;
        try {
            root = MAPPER.readTree(Files.readString(file, StandardCharsets.UTF_8));
        } catch (JsonProcessingException e) {
            throw new IOException(file + " is not valid JSON: " + e.getOriginalMessage(), e);
        }
        if (root == null || root.isMissingNode()) return notes;
        if (!root.isArray()) throw new IOException(file + " must be a JSON array of notes");
        for (JsonNode node : root) {
            if (node.path("text").isTextual() && !node.path("text").asText().isBlank()) {
                notes.add(new Note(node.path("time").asText(""), node.path("text").asText()));
            }
        }
        return notes;
    }

    private void write(List<Note> notes) throws IOException {
        ArrayNode array = MAPPER.createArrayNode();
        notes.forEach(note -> array.addObject().put("time", note.time()).put("text", note.text()));
        Files.createDirectories(file.getParent());
        Path temp = file.resolveSibling(FILE_NAME + ".tmp");
        Files.writeString(temp, MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(array) + "\n", StandardCharsets.UTF_8);
        Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }
}
