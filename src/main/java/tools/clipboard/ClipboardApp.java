package tools.clipboard;

import core.app.Action;
import core.app.Param;
import tools.ActionApp;

import java.util.List;

public final class ClipboardApp extends ActionApp {

    public ClipboardApp() {
        super("clipboard", "Clipboard", "Copy a text to the clipboard or read what is there");
    }

    @Override
    public List<Action> actions() {
        return List.of(
                new Action("paste", "Text that is in the clipboard now", List.of(), args -> Clipboard.paste()),
                new Action("copy", "Put a text into the clipboard",
                        List.of(Param.rest("text", "Text to copy")),
                        args -> Clipboard.copy(args.require("text"))).changing());
    }
}
