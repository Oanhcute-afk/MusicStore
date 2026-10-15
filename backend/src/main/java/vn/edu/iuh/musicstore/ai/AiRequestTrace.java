package vn.edu.iuh.musicstore.ai;

import java.util.*;

/** Per-request provenance. Propagate explicitly to bounded worker; never store question or identity. */
public final class AiRequestTrace implements AutoCloseable {
    private static final ThreadLocal<AiRequestTrace> CURRENT = new ThreadLocal<>();
    private final long start = System.nanoTime();
    private volatile boolean catalog, redis, geminiAttempt, geminiResult, cached, memoryUsed;
    private volatile String failure = "";
    public static AiRequestTrace begin() {
        var t = new AiRequestTrace();
        CURRENT.set(t);
        return t;
    }

    public static AiRequestTrace current() {
        return CURRENT.get();
    }

    public static void catalog() {
        var t = current();
        if (t != null)
            t.catalog = true;
    }

    public static void redis() {
        var t = current();
        if (t != null)
            t.redis = true;
    }

    public static void attempted() {
        var t = current();
        if (t != null)
            t.geminiAttempt = true;
    }

    public static void gemini() {
        var t = current();
        if (t != null)
            t.geminiResult = true;
    }

    public static void cached() {
        var t = current();
        if (t != null) {
            t.cached = true;
            t.geminiResult = true;
        }
    }

    public static void memoryUsed() {
        var t = current();
        if (t != null)
            t.memoryUsed = true;
    }

    public boolean usedMemory() {
        return memoryUsed;
    }

    public static void failed(String kind) {
        var t = current();
        if (t != null)
            t.failure = kind;
    }

    public static <T> T inWorker(AiRequestTrace t, java.util.concurrent.Callable<T> action) throws Exception {
        var old = CURRENT.get();
        try {
            if (t == null)
                CURRENT.remove();
            else
                CURRENT.set(t);
            return action.call();
        } finally {
            if (old == null)
                CURRENT.remove();
            else
                CURRENT.set(old);
        }
    }

    public List<String> sources() {
        List<String> s = new ArrayList<>();
        if (catalog)
            s.add("MARIADB");
        if (redis)
            s.add("REDIS_VECTOR");
        if (geminiResult)
            s.add(cached ? "GEMINI_CACHED" : "GEMINI");
        return List.copyOf(s);
    }

    public long duration() {
        return (System.nanoTime() - start) / 1000000;
    }

    public boolean usedCatalog() {
        return catalog;
    }

    public boolean usedRedis() {
        return redis;
    }

    public boolean calledGemini() {
        return geminiAttempt;
    }

    public boolean isCached() {
        return cached;
    }

    public String outcome(boolean completed) {
        if (!completed)
            return "ERROR";
        if (!failure.isBlank() && !geminiResult)
            return failure;
        return "SUCCESS";
    }

    @Override
    public void close() {
        CURRENT.remove();
    }
}
