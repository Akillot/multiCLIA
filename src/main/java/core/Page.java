package core;

import core.app.App;
import core.app.Command;
import core.commands.SearchingManager;
import core.ui.Navigation;
import core.ui.configs.DisplayManager;
import core.ui.input.Suggestion;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import static core.ui.configs.DisplayManager.clearTerminal;
import static core.ui.configs.DisplayManager.displayRow;
import static core.ui.configs.TextConfigs.insertControlChars;

public abstract class Page implements App {

    private static final List<Suggestion> PAGE_CONTROLS = List.of(
            new Suggestion("clear", "Clear the screen", false),
            new Suggestion("help", "Show this page again", false),
            new Suggestion("home", "Go to the main menu", false),
            new Suggestion("quit", "Back to the previous page", false));

    static final String OTHER_APP = "[other app] ";

    private final Runnable screen = this::drawPage;
    private final String id;
    private final String name;
    private final String description;

    protected Page(String id, String name, String description) {
        this.id = id;
        this.name = name;
        this.description = description;
    }

    @Override public String id() { return id; }
    @Override public String name() { return name; }
    @Override public String description() { return description; }

    @Override
    public void run() {
        displayMenu();
    }

    public void displayMenu() {
        Navigation.get().enter(screen);

        while (Navigation.get().isInside(screen)) {
            DisplayManager.displayPrompt();
            String input = readPageCommand();

            switch (input.toLowerCase(Locale.ROOT)) {
                case "clear" -> clearTerminal();
                case "help" -> drawPage();
                case "home" -> Navigation.get().home();
                case "quit" -> Navigation.get().leave(screen);
                default -> runCommand(input);
            }
        }
    }

    private void runCommand(String input) {
        Optional<Command> command = findCommand(input);
        if (command.isPresent()) {
            if (command.get().run()) drawPage();
        } else if (input.equalsIgnoreCase(id)) {
            drawPage();
        } else {
            runFromMenu(input);
        }
    }

    private static void runFromMenu(String input) {
        try {
            SearchingManager.execute(input);
        } catch (Exception e) {
            DisplayManager.displayError(e);
        }
    }

    protected void drawPage() {}

    protected void displayListOfCommands() {
        insertControlChars('n', 1);
        commands().forEach(command -> displayRow(command.name(), command.description()));
        insertControlChars('n', 1);
        PAGE_CONTROLS.forEach(control -> displayRow(control.text(), control.description()));
        insertControlChars('n', 1);
    }

    private Optional<Command> findCommand(String input) {
        return commands().stream()
                .filter(command -> command.name().equalsIgnoreCase(input))
                .findFirst();
    }

    private String readPageCommand() {
        return DisplayManager.readPageCommand(suggestions()).trim();
    }

    List<Suggestion> suggestions() {
        List<Suggestion> suggestions = new ArrayList<>();
        commands().forEach(command -> suggestions.add(new Suggestion(command.name(), command.description(), false)));
        suggestions.addAll(PAGE_CONTROLS);

        Set<String> taken = new HashSet<>();
        suggestions.forEach(suggestion -> taken.add(suggestion.text()));
        for (Suggestion other : SearchingManager.menuSuggestions()) {
            if (isOwn(other.text()) || !taken.add(other.text())) continue;
            suggestions.add(new Suggestion(other.text(), OTHER_APP + other.description(), other.takesArguments()));
        }
        return suggestions;
    }

    private boolean isOwn(String text) {
        return text.equalsIgnoreCase(id) || text.toLowerCase(Locale.ROOT).startsWith(id + ".");
    }

    protected static void unknownCommand(String input) {
        if (!input.isEmpty()) DisplayManager.displayUnknownCommand(input);
    }
}
