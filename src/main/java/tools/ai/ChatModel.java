package tools.ai;

import java.io.IOException;

public interface ChatModel {

    String name();

    String reply(String prompt) throws IOException;
}
