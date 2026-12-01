package vn.edu.iuh.musicstore.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.iuh.musicstore.model.Order;
import vn.edu.iuh.musicstore.model.User;
import vn.edu.iuh.musicstore.repository.OrderItemRepository;
import vn.edu.iuh.musicstore.repository.OrderRepository;

import java.math.BigDecimal;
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
        when(orders.lockById(100L)).thenReturn(Optional.of(order));
        when(orders.findById(100L)).thenReturn(Optional.of(order));
        when(lines.findByOrderId(100L)).thenReturn(List.of());

        caseRow = new LinkedHashMap<>();
        caseRow.put("id", 5L);
        caseRow.put("order_id", 100L);
        caseRow.put("order_item_id", 50L);
        caseRow.put("requested_quantity", 1);
        caseRow.put("kind", "WARRANTY");
        caseRow.put("status", "SUBMITTED");
        caseRow.put("cancel_state", null);

        when(db.queryForList(contains("FROM order_cases c"), eq(5L))).thenAnswer(inv -> List.of(new LinkedHashMap<>(caseRow)));
        when(db.queryForList(contains("FROM order_case_events e LEFT JOIN users"), eq(5L))).thenReturn(List.of());
        when(db.queryForList(contains("FROM order_case_images"), eq(Long.class), eq(5L))).thenReturn(List.of());
    }

    @Test
    void staffAcceptsSubmittedCaseAndForwardsToLeader() {
        actor.setRole("STAFF");
        service.act(5L, "ACCEPT", "Da kiem tra thong tin hop le va chuyen Leader", null, null, null, null, false, false);

        verify(db).update(contains("SET status=?,updated_at=CURRENT_TIMESTAMP(6)"), eq("RECEIVED"), eq(5L));
        verify(notifications).staffNotice(eq(100L), eq("cases"), eq(5L), contains("đã tiếp nhận"),
            contains("Da kiem tra thong tin hop le"), eq("STAFF_LEADER"), eq("ADMIN"));
    }

    @Test
    void staffCannotInspectOrRequestCancelAfterReceivingCase() {
        actor.setRole("STAFF");
        caseRow.put("status", "RECEIVED");

        var inspectEx = assertThrows(ResponseStatusException.class,
            () -> service.act(5L, "INSPECT", "Kiem tra san pham bi loi", null, null, null, null, false, false));
        assertEquals(HttpStatus.FORBIDDEN, inspectEx.getStatusCode());

        var cancelEx = assertThrows(ResponseStatusException.class,
            () -> service.act(5L, "REQUEST_CANCEL", "Gui huy sau khi da tiep nhan", null, null, null, null, false, false));
        assertEquals(HttpStatus.BAD_REQUEST, cancelEx.getStatusCode());
    }

    @Test
    void staffCanRequestCancelOnSubmittedCaseAndNotifiesLeadersOnly() {
        actor.setRole("STAFF");
        service.act(5L, "REQUEST_CANCEL", "San pham bi roi vo do nguoi dung khong thuoc bao hanh", null, null, null, null, false, false);

        verify(db).update(contains("SET status=?,updated_at=CURRENT_TIMESTAMP(6)"), eq("SUBMITTED"), eq(5L));
        verify(db).update(contains("INSERT INTO order_case_events"), eq(5L), eq(10L), eq("CANCEL_REQUEST"),
            eq("San pham bi roi vo do nguoi dung khong thuoc bao hanh"));
        verify(notifications).staffNotice(eq(100L), eq("cases"), eq(5L), contains("hủy hồ sơ #5"),
            contains("San pham bi roi vo"), eq("STAFF_LEADER"), eq("ADMIN"));
        verify(notifications, never()).send(anyLong(), anyLong(), anyString(), anyString());
        verify(audit).record(eq("REQUEST_CANCEL"), eq("order_cases"), eq(5L), anyMap(), anyMap());
    }

    @Test
    void staffCannotAcceptOrSubmitDuplicateCancelRequestWhilePending() {
        actor.setRole("STAFF");
        caseRow.put("cancel_state", "CANCEL_REQUEST");

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
            () -> service.act(5L, "REQUEST_CANCEL", "Gui lai ly do huy lan hai", null, null, null, null, false, false)).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
            () -> service.act(5L, "ACCEPT", "Co tinh tiep nhan khi dang cho huy", null, null, null, null, false, false)).getStatusCode());
    }

    @Test
    void staffCannotApproveOrRejectCancelRequest() {
        actor.setRole("STAFF");
        caseRow.put("cancel_state", "CANCEL_REQUEST");

        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
            () -> service.act(5L, "APPROVE_CANCEL", "Tu xac nhan huy", null, null, null, null, false, false)).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
            () -> service.act(5L, "REJECT_CANCEL", "Tu tu choi huy", null, null, null, null, false, false)).getStatusCode());
    }

    @Test
    void leaderApprovesCancelRequestOnSubmittedClosesCaseAndResolvesComplaint() {
        actor.setRole("STAFF_LEADER");
        caseRow.put("kind", "COMPLAINT");
        caseRow.put("status", "SUBMITTED");
        caseRow.put("cancel_state", "CANCEL_REQUEST");
        when(db.queryForList(contains("status='CANCEL_REQUEST'"), eq(String.class), eq(5L)))
            .thenReturn(List.of("Khach gui sai san pham khong thuoc don"));
        when(db.queryForList(contains("kind='COMPLAINT' AND status<>'CLOSED'"), eq(Long.class), eq(100L), eq(5L)))
            .thenReturn(List.of());
        when(orderService.finishItemCase(eq(100L), eq("REJECT"), eq(50L), eq(1), eq(false), anyString(), eq(true)))
            .thenReturn(BigDecimal.ZERO);

        service.act(5L, "APPROVE_CANCEL", "Dong y huy yeu cau theo bao cao nhan vien", null, null, null, null, false, false);

        verify(orderService).finishItemCase(100L, "REJECT", 50L, 1, false, "Dong y huy yeu cau theo bao cao nhan vien", true);
        verify(db).update(contains("SET decision='REJECT'"), eq("Khach gui sai san pham khong thuoc don"),
            eq("Dong y huy yeu cau theo bao cao nhan vien"), eq(BigDecimal.ZERO), eq(5L));
        verify(db).update(contains("SET status=?,updated_at=CURRENT_TIMESTAMP(6)"), eq("CLOSED"), eq(5L));
        verify(db).update(contains("INSERT INTO order_case_events"), eq(5L), eq(10L), eq("CANCEL_APPROVED"),
            eq("Dong y huy yeu cau theo bao cao nhan vien"));
        verify(notifications).send(eq(200L), eq(100L), contains("#5"), eq("Dong y huy yeu cau theo bao cao nhan vien"));
        verify(notifications).staffNotice(eq(100L), eq("cases"), eq(5L), contains("xác nhận hủy"),
            eq("Dong y huy yeu cau theo bao cao nhan vien"), eq("STAFF"));
    }

    @Test
    void leaderRejectsCancelRequestKeepsSubmittedAndNotifiesStaff() {
        actor.setRole("STAFF_LEADER");
        caseRow.put("status", "SUBMITTED");
        caseRow.put("cancel_state", "CANCEL_REQUEST");

        service.act(5L, "REJECT_CANCEL", "Yeu cau hop le, de nghi tiep nhan xu ly", null, null, null, null, false, false);

        verify(db).update(contains("SET status=?,updated_at=CURRENT_TIMESTAMP(6)"), eq("SUBMITTED"), eq(5L));
        verify(db).update(contains("INSERT INTO order_case_events"), eq(5L), eq(10L), eq("CANCEL_REJECTED"),
            eq("Yeu cau hop le, de nghi tiep nhan xu ly"));
        verify(notifications).staffNotice(eq(100L), eq("cases"), eq(5L), contains("không đồng ý hủy"),
            eq("Yeu cau hop le, de nghi tiep nhan xu ly"), eq("STAFF"));
        verify(notifications, never()).send(anyLong(), anyLong(), anyString(), anyString());
    }
}
