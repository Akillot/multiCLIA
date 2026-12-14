package core.ui.input;

import java.io.ByteArrayOutputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.util.regex.Pattern;

final class CurrentLine extends FilterOutputStream {

    private static final Pattern NOT_COLOR_SEQUENCE = Pattern.compile("\\x1B\\[[0-?]*[ -/]*[@-ln-~]");

    private final Charset charset;
    private final ByteArrayOutputStream line = new ByteArrayOutputStream();

    CurrentLine(OutputStream target, Charset charset) {
        super(target);
        this.charset = charset;
    }

    @Override
    public synchronized void write(int b) throws IOException {
        out.write(b);
        remember((byte) b);
    }

    @Override
    public synchronized void write(byte[] bytes, int offset, int length) throws IOException {
        out.write(bytes, offset, length);
        for (int i = offset; i < offset + length; i++) {
            remember(bytes[i]);
        }
    }

    synchronized String text() {
        return NOT_COLOR_SEQUENCE.matcher(line.toString(charset)).replaceAll("");
    }

    synchronized void clear() {
        line.reset();
    }

    private void remember(byte b) {
        if (b == '\n' || b == '\r') {
            line.reset();
        } else {
            line.write(b);
        }
    }
}
