package core.app;

public record SimpleApp(String id,
                        String name,
                        String description,
                        Runnable action) implements App {

    @Override
    public void run() {
        action.run();
    }
}
