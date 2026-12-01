package vn.edu.iuh.musicstore.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.iuh.musicstore.model.Order;
import vn.edu.iuh.musicstore.model.OrderItem;
import vn.edu.iuh.musicstore.model.User;
import vn.edu.iuh.musicstore.repository.OrderItemRepository;
import vn.edu.iuh.musicstore.repository.OrderRepository;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ComplaintCaseServiceTest {
    private JdbcTemplate db;
    private CurrentUser current;
    private OrderRepository orders;
    private OrderItemRepository lines;
    private OrderService orderService;
    private CustomerNotificationService notifications;
    private AuditLog audit;
    private ComplaintCaseService service;

    private User actor;
    private Order order;
    private OrderItem line;
    private Map<String, Object> caseRow;

    @BeforeEach
    void setUp() {
        db = mock(JdbcTemplate.class);
        current = mock(CurrentUser.class);
        orders = mock(OrderRepository.class);
        lines = mock(OrderItemRepository.class);
        orderService = mock(OrderService.class);
        notifications = mock(CustomerNotificationService.class);
        audit = mock(AuditLog.class);

        service = new ComplaintCaseService(db, current, orders, lines, orderService, notifications);
        ReflectionTestUtils.setField(service, "audit", audit);

        actor = new User();
        actor.setId(10L);
        actor.setRole("STAFF");
        when(current.get()).thenReturn(actor);

        order = new Order();
        order.setId(100L);
        order.setCustomerId(200L);
        order.setOrderCode("MS-100");
        order.setStatus("DELIVERED");
        order.setCompletedAt(LocalDateTime.now().minusDays(1));
        when(orders.lockById(100L)).thenReturn(Optional.of(order));
        when(orders.findById(100L)).thenReturn(Optional.of(order));

        line = new OrderItem();
        line.setId(50L);
        line.setOrderId(100L);
        line.setQuantity(2);
        line.setRefundedQuantity(0);
        when(lines.lockByOrderId(100L)).thenReturn(List.of(line));
        when(lines.findByOrderId(100L)).thenReturn(List.of(line));

        caseRow = new LinkedHashMap<>();
        caseRow.put("id", 5L);
        caseRow.put("order_id", 100L);
        caseRow.put("order_item_id", 50L);
        caseRow.put("requested_quantity", 1);
        caseRow.put("kind", "COMPLAINT");
        caseRow.put("status", "SUBMITTED");
        caseRow.put("cancel_state", null);

        when(db.queryForList(contains("FROM order_cases c"), eq(5L))).thenAnswer(inv -> List.of(new LinkedHashMap<>(caseRow)));
        when(db.queryForList(contains("FROM order_case_events e LEFT JOIN users"), eq(5L))).thenReturn(List.of());
        when(db.queryForList(contains("FROM order_case_images"), eq(Long.class), eq(5L))).thenReturn(List.of());
        when(db.queryForList(contains("FROM instrument_serials"), eq(Long.class), eq(50L))).thenReturn(List.of());
        when(db.queryForList(contains("FROM order_item_complaint_blocks"), any(Object.class), any(Object.class))).thenReturn(List.of());
        when(db.queryForObject(contains("SELECT MAX(id)"), eq(Long.class), eq(100L))).thenReturn(5L);
        when(db.queryForObject(contains("SELECT COUNT(*) FROM order_cases"), eq(Long.class), eq(100L), eq(50L))).thenReturn(2L);
    }

    @Test
    void customerCanSubmitMultipleComplaintsAndReceivesThankYouNotice() {
        actor.setId(200L);
        actor.setRole("CUSTOMER");

        @SuppressWarnings("unchecked")
        Map<String, Object> res = (Map<String, Object>) service.create(100L, "COMPLAINT", "San pham bi re am thanh lan 2", 50L, 1, List.of(), null);

        assertEquals("Cảm ơn bạn đã gửi khiếu nại, chúng tôi sẽ xem xét, vui lòng không gửi nhiều lần", res.get("submissionNotice"));
        verify(notifications).send(eq(200L), eq(100L), anyString(),
            eq("Cảm ơn bạn đã gửi khiếu nại, chúng tôi sẽ xem xét, vui lòng không gửi nhiều lần"));
    }

    @Test
    void blockedCustomerCannotSubmitComplaintForBlockedItem() {
        actor.setId(200L);
        actor.setRole("CUSTOMER");
        when(db.queryForList(contains("FROM order_item_complaint_blocks"), eq(200L), eq(50L)))
            .thenReturn(List.of(Map.of("id", 1L, "reason", "Spam khieu nai nhieu lan")));

        var ex = assertThrows(ResponseStatusException.class,
            () -> service.create(100L, "COMPLAINT", "Gui lai khieu nai sau khi bi cam", 50L, 1, List.of(), null));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertTrue(ex.getReason().contains("Spam khieu nai nhieu lan"));
    }

    @Test
    void staffAcceptsNotifiesCustomerAndInspectsSendsToLeader() {
        actor.setRole("STAFF");
        service.act(5L, "ACCEPT", "Da tiep nhan ho so khieu nai", null, null, null, null, false, false);
        verify(db).update(contains("SET status=?,updated_at=CURRENT_TIMESTAMP(6)"), eq("RECEIVED"), eq(5L));
        verify(notifications).send(eq(200L), eq(100L), contains("Đã tiếp nhận"),
            contains("đã được tiếp nhận và đang trong quá trình xử lý"));

        caseRow.put("status", "RECEIVED");
        service.act(5L, "INSPECT", "Kiem tra thay loi mach dien, chuyen Leader quyet dinh", null, null, null, null, false, false);
        verify(db).update(contains("SET inspection=?"), eq("Kiem tra thay loi mach dien, chuyen Leader quyet dinh"), eq(5L));
        verify(db).update(contains("SET status=?,updated_at=CURRENT_TIMESTAMP(6)"), eq("INSPECTED"), eq(5L));
        verify(notifications).staffNotice(eq(100L), eq("cases"), eq(5L), contains("kiểm tra"),
            contains("Staff Leader"), eq("STAFF_LEADER"), eq("ADMIN"));
    }

    @Test
    void staffCanSendRequestsToLeaderRepeatedlyWithoutDuplicateBlocking() {
        actor.setRole("STAFF");
        caseRow.put("status", "RECEIVED");

        service.act(5L, "LEADER_REQUEST", "Khach gui khieu nai lien tuc lan 1", null, null, null, null, false, false);
        service.act(5L, "LEADER_REQUEST", "Khach tiep tuc spam khieu nai lan 2", null, null, null, null, false, false);

        verify(notifications, times(2)).staffNotice(eq(100L), eq("cases"), eq(5L), contains("Leader"),
            anyString(), eq("STAFF_LEADER"), eq("ADMIN"));
        verify(notifications, never()).send(anyLong(), anyLong(), anyString(), anyString());
    }

    @Test
    void onlyAdminCanBlockAndUnblockCustomerForItem() {
        actor.setRole("STAFF");
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
            () -> service.blockCustomerForItem(5L, "Khach spam qua nhieu")).getStatusCode());

        actor.setRole("STAFF_LEADER");
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
            () -> service.blockCustomerForItem(5L, "Khach spam qua nhieu")).getStatusCode());

        actor.setRole("ADMIN");
        service.blockCustomerForItem(5L, "Khach spam khieu nai nhieu lan");
        verify(db).update(contains("INSERT INTO order_item_complaint_blocks"), eq(100L), eq(50L), eq(200L), eq(10L),
            eq("Khach spam khieu nai nhieu lan"));
        verify(notifications).send(eq(200L), eq(100L), contains("khóa quyền gửi khiếu nại"), contains("Khach spam khieu nai nhieu lan"));
        verify(audit).record(eq("BLOCK_COMPLAINT"), eq("order_cases"), eq(5L), anyMap(), anyMap());
    }
}
