package vn.edu.iuh.musicstore.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.iuh.musicstore.model.Order;
import vn.edu.iuh.musicstore.model.Payment;
import vn.edu.iuh.musicstore.model.User;
import vn.edu.iuh.musicstore.repository.*;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OrderCancellationApprovalTest {
    private final OrderRepository orders = mock(OrderRepository.class);
    private final OrderItemRepository lines = mock(OrderItemRepository.class);
    private final PaymentRepository payments = mock(PaymentRepository.class);
    private final OrderStatusHistoryRepository history = mock(OrderStatusHistoryRepository.class);
    private final ShipmentRepository shipments = mock(ShipmentRepository.class);
    private final CurrentUser current = mock(CurrentUser.class);
    private final CustomerNotificationService notifications = mock(CustomerNotificationService.class);
    private final InventoryLedger ledger = mock(InventoryLedger.class);
    private final OrderService service = new OrderService(orders, lines, payments, history,
        mock(ProductVariantRepository.class), mock(ProductRepository.class), mock(CouponRepository.class),
        shipments, mock(CartItemRepository.class), mock(UserRepository.class), mock(CatalogService.class),
        current, notifications, mock(CouponWalletService.class), ledger);
    private final Order order = new Order();

    @BeforeEach
    void setup() {
        org.springframework.test.util.ReflectionTestUtils.setField(service, "orderPagingDb", mock(org.springframework.jdbc.core.JdbcTemplate.class));
        actor(2L, "CUSTOMER");
        order.setId(1L);
        order.setCustomerId(2L);
        order.setOrderCode("TEST");
        order.setStatus("PREPARING");
        order.setPaymentMethod("COD");
        order.setInventoryDeducted(false);
        when(orders.lockById(1L)).thenReturn(Optional.of(order));
        when(shipments.lockByOrderId(1L)).thenReturn(Optional.empty());
        when(lines.findByOrderId(1L)).thenReturn(List.of());
        when(payments.lockByOrderId(1L)).thenReturn(List.of());
        when(payments.findByOrderIdOrderByCreatedAtDesc(1L)).thenReturn(List.of());
        when(history.findByOrderIdOrderByChangedAtAsc(1L)).thenReturn(List.of());
    }

    private void actor(Long id, String role) {
        User user = new User();
        user.setId(id);
        user.setRole(role);
        user.setIsActive(true);
        when(current.get()).thenReturn(user);
    }

    private String requestVersion() {
        return order.getCancelRequestedAt().toString();
    }

    @Test
    void customerOnlyRequestsFromConfirmedOrPreparing() {
        for (String status : List.of("PENDING", "INFO_INVALID", "READY_TO_SHIP", "SHIPPING", "DELIVERED", "CANCELLED")) {
            order.setStatus(status);
            assertThrows(ResponseStatusException.class, () -> service.cancelMine(1L, "Không còn nhu cầu"));
            assertEquals(status, order.getStatus());
        }
        order.setStatus("CONFIRMED");
        service.cancelMine(1L, "Không còn nhu cầu");
        assertEquals("CANCEL_REQUESTED", order.getStatus());
        assertEquals("CONFIRMED", order.getCancelPreviousStatus());
        assertNull(order.getCancelledAt());
        verifyNoInteractions(ledger);
    }

    @Test
    void rejectionRestoresPreparingNotConfirmed() {
        service.cancelMine(1L, "Cần đổi nhạc cụ");
        actor(3L, "STAFF");
        service.decideCancellation(1L, false, "Không thể chấp nhận", requestVersion());
        assertEquals("PREPARING", order.getStatus());
        assertEquals("REJECTED", order.getCancelDecision());
        assertNull(order.getCancelReason());
        verifyNoInteractions(ledger);
    }

    @Test
    void staffProposalRequiresLeaderOrAdminAndPreservesReason() {
        actor(3L, "STAFF");
        service.requestStaffCancellation(1L, "Nhạc cụ bị lỗi");
        assertEquals("CANCEL_REQUESTED", order.getStatus());
        assertThrows(ResponseStatusException.class, () -> service.decideCancellation(1L, true, "", requestVersion()));
        actor(2L, "CUSTOMER");
        assertThrows(ResponseStatusException.class, () -> service.decideCancellation(1L, true, "", requestVersion()));
        actor(4L, "STAFF_LEADER");
        service.decideCancellation(1L, true, "", requestVersion());
        assertEquals("CANCELLED", order.getStatus());
        assertEquals("Nhạc cụ bị lỗi", order.getCancelReason());
        assertEquals(4L, order.getCancelDecidedBy());
        verify(notifications).send(eq(2L), eq(1L), eq("Đơn hàng đã hủy"), contains("Nhạc cụ bị lỗi"));
        assertThrows(ResponseStatusException.class, () -> service.decideCancellation(1L, true, "", requestVersion()));
    }

    @Test
    void paidOnlineApprovalMarksRefundPending() {
        order.setPaymentMethod("VNPAY");
        Payment payment = new Payment();
        payment.setStatus("PAID");
        when(payments.lockByOrderId(1L)).thenReturn(List.of(payment));
        service.cancelMine(1L, "Muốn đổi loại đàn");
        assertEquals("PAID", payment.getStatus());
        actor(3L, "STAFF");
        service.decideCancellation(1L, true, "", requestVersion());
        assertEquals("REFUND_PENDING", payment.getStatus());
        verify(payments).save(payment);
    }

    @Test
    void anotherStaffCannotRequestCancellationOfAssignedOrder() {
        order.setProcessingStaffId(3L);
        actor(4L, "STAFF");
        assertThrows(ResponseStatusException.class, () -> service.requestStaffCancellation(1L, "Nhạc cụ bị lỗi"));
        assertEquals("PREPARING", order.getStatus());
    }

    @Test
    void genericStatusEndpointCannotBypassApproval() {
        actor(3L, "STAFF");
        assertThrows(ResponseStatusException.class, () -> service.transition(1L, "CANCELLED", "Lý do hủy"));
        assertThrows(ResponseStatusException.class, () -> service.transition(1L, "CANCEL_REQUESTED", "Lý do hủy"));
        assertEquals("PREPARING", order.getStatus());
    }

    @Test
    void wrongCustomerAndStaleRequestAreRejected() {
        actor(99L, "CUSTOMER");
        assertThrows(ResponseStatusException.class, () -> service.cancelMine(1L, "Không còn nhu cầu"));
        actor(2L, "CUSTOMER");
        service.cancelMine(1L, "Không còn nhu cầu");
        actor(3L, "STAFF");
        assertThrows(ResponseStatusException.class, () -> service.decideCancellation(1L, true, "", "2000-01-01T00:00:00"));
        assertEquals("CANCEL_REQUESTED", order.getStatus());
    }
}
