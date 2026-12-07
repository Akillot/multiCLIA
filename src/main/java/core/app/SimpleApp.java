package core.app;

import java.util.List;

public record SimpleApp(String id,
                        String name,
                        List<String> aliases,
                        String description,
                        Runnable action) implements App {

    public SimpleApp {
        aliases = List.copyOf(aliases);
    }

    @Override
    public void run() {
        action.run();
    }
}
