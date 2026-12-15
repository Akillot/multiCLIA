package core.ui.input;

import core.ui.configs.DisplayManager;
import org.jline.reader.Candidate;
import org.jline.reader.Completer;
import org.jline.reader.LineReader;
import org.jline.reader.ParsedLine;
import org.jline.reader.Parser;
import org.jline.utils.AttributedString;
import org.jline.utils.AttributedStringBuilder;

import java.util.List;

import static core.ui.configs.AppearanceConfigs.getDefaultTextAlignment;
import static core.ui.configs.TextConfigs.alignment;

final class LineCompletion implements Completer, Parser {

    private List<Suggestion> suggestions = List.of();

    void use(List<Suggestion> suggestions) {
        this.suggestions = List.copyOf(suggestions);
    }

    @Override
    public void complete(LineReader reader, ParsedLine line, List<Candidate> candidates) {
        int width = reader.getTerminal().getWidth();
        for (int i = 0; i < suggestions.size(); i++) {
            Suggestion suggestion = suggestions.get(i);
            candidates.add(new Candidate(suggestion.text(), row(suggestion, width), null, null, null, null,
                    suggestion.takesArguments(), i));
        }
    }

    static String row(Suggestion suggestion, int terminalWidth) {
        AttributedString row = AttributedString.fromAnsi(alignment(getDefaultTextAlignment())
                + DisplayManager.formatRow(suggestion.text(), suggestion.description()));
        int width = Math.max(1, terminalWidth - 1);
        int padding = Math.max(0, width - row.columnLength());
        return new AttributedStringBuilder()
                .append(row.columnSubSequence(0, width))
                .append(" ".repeat(padding))
                .toAnsi();
    }

    @Override
    public ParsedLine parse(String line, int cursor, ParseContext context) {
        return new WholeLine(line, cursor);
    }

    private record WholeLine(String line, int cursor) implements ParsedLine {
        @Override public String word() { return line; }
        @Override public int wordCursor() { return cursor; }
        @Override public int wordIndex() { return 0; }
        @Override public List<String> words() { return List.of(line); }
    }
}
