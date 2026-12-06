package core;

public class InvalidCommandIndexException extends RuntimeException {
    public InvalidCommandIndexException(int index) {
        super("Invalid command index " + index
                + ". Check core/commands/CommandHandler.ExecuteCommand()");
    }
}
