package core.ui;

import java.io.PrintStream;

public final class Spinner implements AutoCloseable {

    static final String[] FRAMES = {"", ".", "..", "..."};
    static final long FRAME_MILLIS = 400;

    private final Thread thread;

    private Spinner(Thread thread) {
        this.thread = thread;
    }

    public static Spinner start(PrintStream out, String prefix, String text, boolean enabled) {
        if (!enabled) return new Spinner(null);
        Thread thread = new Thread(() -> {
            int frame = 0;
            try {
                while (!Thread.currentThread().isInterrupted()) {
                    out.print("\r\033[2K" + prefix + text + FRAMES[frame]);
                    out.flush();
                    frame = (frame + 1) % FRAMES.length;
                    Thread.sleep(FRAME_MILLIS);
                }
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            } finally {
                out.print("\r\033[2K");
                out.flush();
            }
        }, "spinner");
        thread.setDaemon(true);
        thread.start();
        return new Spinner(thread);
    }

    public static String frame(int index) {
        return FRAMES[Math.floorMod(index, FRAMES.length)];
    }

    @Override
    public void close() {
        if (thread == null) return;
        thread.interrupt();
        try {
            thread.join(1_000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
