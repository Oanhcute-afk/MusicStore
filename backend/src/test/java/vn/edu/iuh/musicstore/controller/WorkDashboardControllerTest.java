package vn.edu.iuh.musicstore.controller;

import java.util.*;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.iuh.musicstore.model.User;
import vn.edu.iuh.musicstore.service.CurrentUser;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WorkDashboardControllerTest {
    private static final class FakeJdbc extends JdbcTemplate {
        final List<Object[]> calls = new ArrayList<>();
        private int source(String sql) {
            assertFalse(sql.contains("UNION ALL"));
            if (sql.contains("FROM orders o WHERE"))
                return 0;
            if (sql.contains("FROM order_cases c JOIN"))
                return 1;
            if (sql.contains("FROM shipments s JOIN"))
                return 2;
            throw new AssertionError(sql);
        }

        boolean empty;

        @Override
        public Map<String, Object> queryForMap(String sql, Object... args) {
            int n = source(sql);
            calls.add(args);
            return Map.of("pending", empty ? 0L : n + 1L, "soon", BigDecimal.valueOf(empty ? 0 : n == 1 ? 1 : 0),
                "overdue", empty ? 0L : n == 2 ? 1L : 0L);
        }

        @Override
        public List<Map<String, Object>> queryForList(String sql, Object... args) {
            int n = source(sql);
            calls.add(args);
            return empty ? List.of() : List.of(Map.of("tab", List.of("orders", "cases", "shipments").get(n),
                "id", 10L + n, "remaining_minutes", List.of(300, 90, - 30).get(n)));
        }
    }

    @Test
    void mergesCountsAndOrdersAcrossIndependentQueriesForStaff() {
        var db = new FakeJdbc();
        var current = mock(CurrentUser.class);
        var user = new User();
        user.setId(12L);
        user.setRole("STAFF");
        when(current.get()).thenReturn(user);
        var result = (Map<?, ?>) new WorkDashboardController(db, current).work();
        assertEquals(Map.of("pending", 6L, "soon", 1L, "overdue", 1L), result.get("summary"));
        var items = (List<?>) result.get("items");
        assertEquals("shipments", ((Map<?, ?>) items.get(0)).get("tab"));
        assertEquals("cases", ((Map<?, ?>) items.get(1)).get("tab"));
        assertEquals(6, db.calls.size());
        assertArrayEquals(new Object[] {
            0, 12L
        }, db.calls.get(4));
    }

    @Test
    void emptyQueueReturnsZerosForLeader() {
        var db = new FakeJdbc();
        db.empty = true;
        var current = mock(CurrentUser.class);
        var user = new User();
        user.setId(9L);
        user.setRole("STAFF_LEADER");
        when(current.get()).thenReturn(user);
        var result = (Map<?, ?>) new WorkDashboardController(db, current).work();
        assertEquals(Map.of("pending", 0L, "soon", 0L, "overdue", 0L), result.get("summary"));
        assertEquals(List.of(), result.get("items"));
        assertArrayEquals(new Object[] {
            1, 1, 1, 9L
        }, db.calls.get(0));
        assertArrayEquals(new Object[] {
            1, 9L
        }, db.calls.get(4));
    }

    @Test
    void customerCannotReadQueue() {
        var db = new FakeJdbc();
        var current = mock(CurrentUser.class);
        var user = new User();
        user.setRole("CUSTOMER");
        when(current.get()).thenReturn(user);
        assertThrows(ResponseStatusException.class, () -> new WorkDashboardController(db, current).work());
        assertTrue(db.calls.isEmpty());
    }

    @Test
    void sortsAndLimitsGlobally() {
        var rows = new ArrayList<Map<String, Object>>();
        for (int i = 149; i >= 0; i--)
            rows.add(Map.of("tab", "orders", "id", i, "remaining_minutes", i - 100));
        var result = WorkDashboardController.prioritize(rows);
        assertEquals(100, result.size());
        assertEquals(0, result.get(0).get("id"));
        assertEquals(99, result.get(99).get("id"));
    }
}
