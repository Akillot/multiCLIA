package tools.notes;

import core.app.Action;
import core.app.Param;
import core.external.ExternalApps;
import tools.ActionApp;

import java.time.LocalDateTime;
import java.util.List;

public final class NotesApp extends ActionApp {

    private final Notes notes;

    public NotesApp() {
        this(new Notes(ExternalApps.defaultHome().resolve(Notes.FILE_NAME), LocalDateTime::now));
    }

    NotesApp(Notes notes) {
        super("notes", "Notes", "Short notes kept on this computer");
        this.notes = notes;
    }

    @Override
    protected String intro() {
        return "Notes live in " + notes.file();
    }

    @Override
    public List<Action> actions() {
        return List.of(
                new Action("list", "All notes", List.of(), args -> notes.list()),
                new Action("search", "Notes that contain a text",
                        List.of(Param.rest("text", "Text to look for")),
                        args -> notes.search(args.require("text"))),
                new Action("add", "Save a note",
                        List.of(Param.rest("text", "Note text")),
                        args -> notes.add(args.require("text"))).changing(),
                new Action("remove", "Delete a note by its number",
                        List.of(Param.required("number", "Note number from notes.list")),
                        args -> notes.remove(args.requireInt("number"))).changing());
    }
}
