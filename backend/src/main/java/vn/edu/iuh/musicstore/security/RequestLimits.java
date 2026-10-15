package vn.edu.iuh.musicstore.security;

import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Component
public class RequestLimits {
    private record Window(long until, int count) {}

    private final Map<String, Window> windows = new HashMap<>();
    public synchronized boolean allow(String key, int limit, long seconds) {
        long now = System.currentTimeMillis();
        windows.entrySet().removeIf(e -> e.getValue().until() <= now);
        Window w = windows.get(key);
        if (w == null) {
            if (windows.size() >= 20000)
                return false;
            windows.put(key, new Window(now + seconds * 1000, 1));
            return true;
        }
        if (w.count() >= limit)
            return false;
        windows.put(key, new Window(w.until(), w.count() + 1));
        return true;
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
}
