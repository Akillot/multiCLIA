package core;

import core.app.App;

import java.util.List;

import static core.ui.configs.AppearanceConfigs.*;
import static core.ui.configs.TextConfigs.insertControlChars;
import static core.ui.configs.TextConfigs.message;
import static java.lang.System.out;

public abstract class Page implements App {

    private final String id;
    private final String name;
    private final List<String> aliases;
    private final String description;

    protected Page(String id, String name, List<String> aliases, String description) {
        this.id = id;
        this.name = name;
        this.aliases = List.copyOf(aliases);
        this.description = description;
    }

    @Override public String id() { return id; }
    @Override public String name() { return name; }
    @Override public List<String> aliases() { return aliases; }
    @Override public String description() { return description; }

    @Override
    public void run() {
        displayMenu();
    }

    public abstract void displayMenu();

    protected void displayListOfCommands(String[][] commands) {
        insertControlChars('n', 1);
        for (String[] command : commands) {
            message("·  " + command[0] + " [" + getColor(getMainColor()) + command[1] + getColor(getLayoutColor()) + "]",
                    getLayoutColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::print);
        }
        insertControlChars('n', 1);
    }
}
