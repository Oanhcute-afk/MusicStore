package vn.edu.iuh.musicstore.security;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RequestLimitsTest {
    @Test
    void blocksSixthAttemptAndSuccessClears() {
        RequestLimits r = new RequestLimits();
        for (int i = 0; i < 5; i++)
            r.login("test");
        assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> r.login("test"));
        r.loginSuccess("test");
        assertDoesNotThrow(() -> r.login("test"));
    }

    @Test
    void independentBuckets() {
        RequestLimits r = new RequestLimits();
        assertTrue(r.allow("ip:a", 1, 60));
        assertFalse(r.allow("ip:a", 1, 60));
        assertTrue(r.allow("ip:b", 1, 60));
    }
}
