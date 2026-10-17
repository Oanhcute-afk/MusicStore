package vn.edu.iuh.musicstore.security;

import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Component
public class RequestLimits {
    private record Window(long until, int count) {}

    private static final int MAX_KEYS = 20000;
    private static final long PURGE_INTERVAL_MS = 30_000;

    private final Map<String, Window> windows = new HashMap<>();
    private long lastPurge = 0;

    public synchronized boolean allow(String key, int limit, long seconds) {
        long now = System.currentTimeMillis();
        purgeExpired(now, false);
        Window w = windows.get(key);
        if (w != null && w.until() <= now) {
            windows.remove(key);
            w = null;
        }
        if (w == null) {
            if (windows.size() >= MAX_KEYS) {
                purgeExpired(now, true);
                if (windows.size() >= MAX_KEYS)
                    return false;
            }
            windows.put(key, new Window(now + seconds * 1000, 1));
            return true;
        }
        if (w.count() >= limit)
            return false;
        windows.put(key, new Window(w.until(), w.count() + 1));
        return true;
    }

    /** Seconds until the window of this key resets (at least 1 while the key is blocked). */
    public synchronized long retryAfterSeconds(String key) {
        Window w = windows.get(key);
        if (w == null)
            return 1;
        return Math.max(1, (w.until() - System.currentTimeMillis() + 999) / 1000);
    }

    public synchronized void clear(String key) {
        windows.remove(key);
    }

    public void login(String key) {
        if (!allow("account:" + key, 5, 900))
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Đăng nhập quá nhiều lần. Vui lòng thử lại sau tối đa 15 phút.");
    }

    public void loginSuccess(String key) {
        clear("account:" + key);
    }

    // Scanning the whole map on every call is O(n) while holding the lock; do it at most every 30 s
    // (or immediately when the map is full) instead.
    private void purgeExpired(long now, boolean force) {
        if (!force && now - lastPurge < PURGE_INTERVAL_MS)
            return;
        lastPurge = now;
        windows.values().removeIf(w -> w.until() <= now);
    }
}
