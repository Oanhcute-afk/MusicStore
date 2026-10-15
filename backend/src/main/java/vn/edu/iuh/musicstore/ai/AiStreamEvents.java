package vn.edu.iuh.musicstore.ai;

import java.util.function.BiConsumer;

/** Request-scoped event sink. No conversation data retained between requests. */
public final class AiStreamEvents {
    private static final ThreadLocal<BiConsumer<String, Object>> SINK = new ThreadLocal<>();
    private AiStreamEvents() {}

    public static void bind(BiConsumer<String, Object> sink) {
        SINK.set(sink);
    }

    public static BiConsumer<String, Object> capture() {
        return SINK.get();
    }

    public static void progress(String text) {
        var sink = capture();
        if (sink != null)
            sink.accept("progress", text);
    }

    public static void clear() {
        SINK.remove();
    }
}
