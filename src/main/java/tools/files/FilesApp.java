package tools.files;

import core.app.Action;
import core.app.Param;
import tools.ActionApp;

import java.util.List;

public final class FilesApp extends ActionApp {

    public FilesApp() {
        super("files", "Files", "Find, read and save files");
    }

    @Override
    protected String intro() {
        return "Folders are relative to " + FileTools.resolve("") + ", ~ is your home folder";
    }

    @Override
    public List<Action> actions() {
        return List.of(
                new Action("list", "Files and folders in a folder",
                        List.of(Param.optional("folder", "Folder, the current one if left out")),
                        args -> FileTools.list(FileTools.resolve(args.get("folder").orElse("")))),
                new Action("find", "Find files by name, e.g. *.pdf or report",
                        List.of(Param.required("pattern", "Name or pattern with * and ?"),
                                Param.optional("folder", "Folder to search, the current one if left out")),
                        args -> FileTools.find(args.require("pattern"), FileTools.resolve(args.get("folder").orElse("")))),
                new Action("largest", "The 10 largest files in a folder and its subfolders",
                        List.of(Param.optional("folder", "Folder, the current one if left out")),
                        args -> FileTools.largest(FileTools.resolve(args.get("folder").orElse("")))),
                new Action("read", "Text of a file",
                        List.of(Param.required("file", "File path")),
                        args -> FileTools.read(FileTools.resolve(args.require("file")))),
                new Action("write", "Save a text as a new file",
                        List.of(Param.required("file", "Path of the new file"), Param.rest("text", "Text to save")),
                        args -> FileTools.write(FileTools.resolve(args.require("file")), args.require("text"))).changing(),
                new Action("append", "Add a text to the end of a file",
                        List.of(Param.required("file", "File path"), Param.rest("text", "Text to add")),
                        args -> FileTools.append(FileTools.resolve(args.require("file")), args.require("text"))).changing());
    }
}
