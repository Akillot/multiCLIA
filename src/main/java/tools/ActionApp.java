package tools;

import core.app.App;
import core.ui.pages.AppPage;

public abstract class ActionApp implements App {

    private final String id;
    private final String name;
    private final String description;

    protected ActionApp(String id, String name, String description) {
        this.id = id;
        this.name = name;
        this.description = description;
    }

    @Override public String id() { return id; }
    @Override public String name() { return name; }
    @Override public String description() { return description; }

    protected String intro() {
        return description;
    }

    @Override
    public void run() {
        AppPage.open(this, this::intro);
    }
}
