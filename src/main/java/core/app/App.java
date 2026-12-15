package core.app;

import java.util.List;

public interface App {
    String id();
    String name();
    default List<Action> actions(){ return List.of(); }
    default List<Command> commands(){ return List.of(); }
    String description();
    void run();
}
