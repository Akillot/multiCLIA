package tools.notify;

import core.app.Action;
import core.app.Param;
import tools.ActionApp;

import java.util.List;

public final class NotifyApp extends ActionApp {

    private final Notifier notifier;

    public NotifyApp() {
        this(Notifier.system());
    }

    NotifyApp(Notifier notifier) {
        super("notify", "Notify", "Desktop notifications and reminders");
        this.notifier = notifier;
    }

    @Override
    public List<Action> actions() {
        return List.of(
                new Action("send", "Show a desktop notification now",
                        List.of(Param.rest("text", "Notification text")),
                        args -> notifier.send(args.require("text"))),
                new Action("remind", "Show a notification later, e.g. remind 20m stretch",
                        List.of(Param.required("in", "Delay: 20m, 1h30m, 90s or minutes"),
                                Param.rest("text", "Reminder text")),
                        args -> notifier.remind(args.require("in"), args.require("text"))).changing());
    }
}
