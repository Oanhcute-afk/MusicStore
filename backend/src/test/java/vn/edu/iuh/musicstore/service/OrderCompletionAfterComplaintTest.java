package vn.edu.iuh.musicstore.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.iuh.musicstore.model.*;
import vn.edu.iuh.musicstore.repository.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OrderCompletionAfterComplaintTest {
    private final OrderRepository orders = mock(OrderRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final OrderStatusHistoryRepository history = mock(OrderStatusHistoryRepository.class);
    private final CustomerNotificationService notifications = mock(CustomerNotificationService.class);
    private final CurrentUser current = mock(CurrentUser.class);
    private final OrderItemRepository lines = mock(OrderItemRepository.class);
    private final PaymentRepository payments = mock(PaymentRepository.class);
    private final OrderService svc = new OrderService(orders, lines, payments, history,
        mock(ProductVariantRepository.class), mock(ProductRepository.class), mock(CouponRepository.class),
        mock(ShipmentRepository.class), mock(CartItemRepository.class), users, mock(CatalogService.class),
        current, notifications, mock(CouponWalletService.class), mock(InventoryLedger.class));
    private final Order o = new Order();
    private final LoyaltyLedger loyalty = mock(LoyaltyLedger.class);

    @BeforeEach
    void setup() {
        org.springframework.test.util.ReflectionTestUtils.setField(svc, "loyalty", loyalty);
        User customer = new User();
        customer.setId(2L);
        customer.setRole("CUSTOMER");
        when(current.get()).thenReturn(customer);
        o.setId(1L);
        o.setCustomerId(2L);
        o.setOrderCode("TEST");
        o.setStatus("DELIVERED");
        o.setCompletedAt(LocalDateTime.now().minusDays(1));
        o.setTotalAmount(new BigDecimal("25020000"));
        when(orders.lockById(1L)).thenReturn(Optional.of(o));
        when(lines.findByOrderId(1L)).thenReturn(List.of());
        when(payments.findByOrderIdOrderByCreatedAtDesc(1L)).thenReturn(List.of());
        when(history.findByOrderIdOrderByChangedAtAsc(1L)).thenReturn(List.of());
    }

    private void resolved() {
        o.setComplaintAt(LocalDateTime.now().minusHours(2));
        o.setComplaintResolvedAt(LocalDateTime.now().minusHours(1));
    }

    @Test
    void normalReceiptKeepsOriginalWording() {
        svc.confirmReceived(1L);
        assertNotNull(o.getFinalizedAt());
        assertNotNull(o.getCustomerConfirmedAt());
        verify(history).save(argThat(h -> "Khách đã xác nhận nhận đủ hàng".equals(h.getNote())));
        verify(notifications).send(eq(2L), eq(1L), eq("Đã xác nhận nhận hàng"), anyString());
    }

    @Test
    void partialRefundCompletesWithoutClaimingFullReceipt() {
        resolved();
        o.setRefundedAmount(new BigDecimal("10710000"));
        svc.confirmReceived(1L);
        svc.confirmReceived(1L);
        assertEquals("DELIVERED", o.getStatus());
        assertNotNull(o.getFinalizedAt());
        assertNull(o.getCustomerConfirmedAt());
        assertEquals(new BigDecimal("10710000"), o.getRefundedAmount());
        verify(loyalty, times(1)).change(2L, 143, "EARN", "TEST", null);
        verify(history, times(1)).save(argThat(h -> h.getNote().startsWith("Hoàn tất sau xử lý khiếu nại")));
        verify(notifications, times(1)).send(eq(2L), eq(1L), eq("Đơn đã hoàn tất"), anyString());
    }

    @Test
    void resolvedWithoutRefundAlsoCompletes() {
        resolved();
        svc.confirmReceived(1L);
        assertNotNull(o.getFinalizedAt());
        assertNull(o.getCustomerConfirmedAt());
        verify(loyalty).change(2L, 250, "EARN", "TEST", null);
    }

    @Test
    void openComplaintBlocksCompletion() {
        o.setComplaintAt(LocalDateTime.now());
        assertThrows(ResponseStatusException.class, () -> svc.confirmReceived(1L));
        assertNull(o.getFinalizedAt());
        verifyNoInteractions(users, history, notifications);
    }

    @Test
    void cancelledFullyRefundedOrderCannotBeCompleted() {
        resolved();
        o.setStatus("CANCELLED");
        o.setRefundedAmount(o.getTotalAmount());
        assertThrows(ResponseStatusException.class, () -> svc.confirmReceived(1L));
        assertNull(o.getFinalizedAt());
        verifyNoInteractions(users, history, notifications);
    }

    @Test
    void automaticCompletionStillWorksAfterResolvedComplaint() {
        resolved();
        o.setCompletedAt(LocalDateTime.now().minusDays(8));
        svc.autoFinalize(1L);
        assertNotNull(o.getFinalizedAt());
        assertNull(o.getCustomerConfirmedAt());
        verify(loyalty).change(2L, 250, "EARN", "TEST", null);
    }
}
