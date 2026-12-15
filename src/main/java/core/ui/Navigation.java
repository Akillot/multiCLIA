package core.ui;

import core.CommandManager;

import java.util.ArrayDeque;
import java.util.Deque;

public final class Navigation {

    private static final Navigation INSTANCE = new Navigation(() -> {
        CommandManager.exitPageFormatting();
        CommandManager.clearAndRestartApp();
    });

    private final Runnable drawMenu;
    private final Deque<Runnable> parents = new ArrayDeque<>();

    Navigation(Runnable drawMenu) {
        this.drawMenu = drawMenu;
    }

    public static Navigation get() {
        return INSTANCE;
    }

    public void enter(Runnable drawPage) {
        parents.push(drawPage);
        drawPage.run();
    }

    public boolean isInside(Runnable drawPage) {
        return parents.contains(drawPage);
    }

    public void leave(Runnable drawPage) {
        parents.remove(drawPage);
        back();
    }

    public void back() {
        if (parents.isEmpty()) {
            drawMenu.run();
        } else {
            parents.peek().run();
        }
    }

    public void home() {
        parents.clear();
        drawMenu.run();
    }
}
