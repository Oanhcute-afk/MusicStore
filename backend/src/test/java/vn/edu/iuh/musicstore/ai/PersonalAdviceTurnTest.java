package vn.edu.iuh.musicstore.ai;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.iuh.musicstore.model.User;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class PersonalAdviceTurnTest {
    /** A deterministic fake for verifying routing and ownership parameters, not SQL integration. */
    static class FakeDb extends JdbcTemplate {
        long customer = - 1, order = - 1;

        @Override
        public <T> List<T> queryForList(String sql, Class<T> type, Object... args) {
            long id = ((Number) args[0]).longValue();
            if (sql.contains("order_code=?"))
                return id == 1 && "MS-TEST-123".equals(args[1]) ? List.of(type.cast(11L)) : List.of();
            return List.of(type.cast(id * 10 + 1));
        }

        @Override
        public List<Map<String, Object>> queryForList(String sql, Object... args) {
            customer = ((Number) args[0]).longValue();
            order = args.length > 1 ? ((Number) args[1]).longValue() : - 1;
            return List.of(Map.of("order_code", "ORDER-" + order, "product_name", "Piano"));
        }
    }

    private User customer(long id) {
        var u = new User();
        u.setId(id);
        u.setRole("CUSTOMER");
        u.setIsActive(true);
        return u;
    }

    @Test
    void followupKeepsOwnedOrder() {
        var db = new FakeDb();
        var ai = new PersonalAdviceService(db);
        var u = customer(1);
        var session = UUID.randomUUID().toString();
        assertEquals("personal-data", ai.answerTurn("Đơn hàng gần nhất của tôi đang ở đâu?", u, session, false).get("mode"));
        assertEquals(11L, db.order);
        ai.answerTurn("Trong đơn đó tôi đã mua những gì?", u, session, false);
        assertEquals(11L, db.order);
        ai.answerTurn("Cây Piano đó còn bảo hành bao lâu?", u, session, false);
        assertEquals(11L, db.order);
    }

    @Test
    void conversationAndCustomerAreIsolated() {
        var db = new FakeDb();
        var ai = new PersonalAdviceService(db);
        var u = customer(1);
        var other = customer(2);
        var session = UUID.randomUUID().toString();
        ai.answerTurn("Đơn MS-TEST-123", u, session, false);
        assertEquals(11L, db.order);
        assertTrue(ai.answerTurn("Đơn MS-TEST-123", other, session, false).get("reply").toString().contains("Không tìm thấy"));
        assertTrue(ai.answerTurn("Trong đơn đó tôi đã mua gì?", other, session, false).get("reply").toString().contains("ngữ cảnh"));
        assertTrue(ai.answerTurn("Trong đơn đó có gì?", u, UUID.randomUUID().toString(), false).get("reply").toString()
            .contains("ngữ cảnh"));
        ai.answerTurn("Đơn hàng gần nhất của tôi", other, session, false);
        assertEquals(2L, db.customer);
        assertEquals(21L, db.order);
        ai.answerTurn("xóa ngữ cảnh", u, session, true);
        assertTrue(ai.answerTurn("Trong đơn đó có gì?", u, session, false).get("reply").toString().contains("ngữ cảnh"));
    }

    @Test
    void publicProductQuestionDoesNotGetPersonalRouting() {
        var ai = new PersonalAdviceService(new FakeDb());
        var u = customer(1);
        assertNull(ai.answerTurn("Cây Piano đó có giá bao nhiêu?", u, UUID.randomUUID().toString(), false));
    }
}
