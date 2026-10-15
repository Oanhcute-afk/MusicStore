package vn.edu.iuh.musicstore.ai;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.List;

/** Bounded process-local telemetry; no credentials, prompts or customer data. */
public final class VectorSyncTelemetry {
    public record Counts(int total, int synced, int pending, int obsolete, Instant checkedAt) {}

    public record Run(String source, Instant startedAt, Instant finishedAt, String status,
        int added, int updated, int removed, String errorCode) {}

    public record View(boolean busy, String status, Counts counts, Run lastRun, List<Run> history) {}

    private static final int LIMIT = 30;
    private final ArrayDeque<Run> history = new ArrayDeque<>();
    private Counts counts;
    private Run lastRun;
    synchronized void progress(int total, int synced, int obsolete) {
        counts = new Counts(total, synced, total - synced, obsolete, Instant.now());
    }

    synchronized void finish(String source, Instant started, int added, int updated, int removed, String errorCode) {
        lastRun = new Run(source, started, Instant.now(), errorCode == null ? "SUCCESS" : "ERROR", added, updated,
            removed, errorCode);
        // Successful no-op auto cycles are shown in lastRun but do not flood the history.
        if (errorCode != null || !"AUTO".equals(source) || added + updated + removed > 0) {
            history.addFirst(lastRun);
            while (history.size() > LIMIT)
                history.removeLast();
        }
    }

    public synchronized View view(boolean busy) {
        return new View(busy, lastRun == null ? "NOT_CHECKED" : lastRun.status(), counts, lastRun, List.copyOf(history));
    }
}
