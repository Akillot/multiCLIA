package tools.web;

import core.app.Action;
import core.app.Param;
import tools.ActionApp;

import java.util.List;

public final class WebApp extends ActionApp {

    public WebApp() {
        super("web", "Web", "Read the text of a web page");
    }

    @Override
    public List<Action> actions() {
        return List.of(new Action("read", "Title and text of a web page, without the HTML",
                List.of(Param.required("url", "Address starting with http:// or https://")),
                args -> WebReader.read(args.require("url"))));
    }
}
