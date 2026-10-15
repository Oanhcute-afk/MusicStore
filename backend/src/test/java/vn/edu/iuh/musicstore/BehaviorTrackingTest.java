package vn.edu.iuh.musicstore;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.iuh.musicstore.service.BehaviorTrackingService;
import vn.edu.iuh.musicstore.service.CurrentUser;
import static org.mockito.Mockito.*;

class BehaviorTrackingTest {
    @Test
    void noConsentNeverStoresBehavior() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        CurrentUser current = mock(CurrentUser.class);
        BehaviorTrackingService tracking = new BehaviorTrackingService(jdbc, current, 90);
        tracking.record("ADD_TO_CART", 1L, 2, null, "a2bd1201-83f6-4e62-9e11-444433332222", "false");
        verifyNoInteractions(jdbc, current);
    }

    @Test
    void anonymousInvalidTokenNeverStoresBehavior() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        CurrentUser current = mock(CurrentUser.class);
        BehaviorTrackingService tracking = new BehaviorTrackingService(jdbc, current, 90);
        tracking.record("PRODUCT_VIEW", 1L, 1, null, "not-an-uuid", "true");
        verifyNoInteractions(jdbc);
    }
}
