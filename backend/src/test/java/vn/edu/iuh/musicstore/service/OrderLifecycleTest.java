package vn.edu.iuh.musicstore.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import vn.edu.iuh.musicstore.model.*;
import vn.edu.iuh.musicstore.repository.*;

class OrderLifecycleTest {
    OrderRepository orders = mock(OrderRepository.class);
    PaymentRepository payments = mock(PaymentRepository.class);
    OrderItemRepository lines = mock(OrderItemRepository.class);
    UserRepository users = mock(UserRepository.class);
    OrderStatusHistoryRepository history = mock(OrderStatusHistoryRepository.class);
    CurrentUser current = mock(CurrentUser.class);
    CustomerNotificationService notifications = mock(CustomerNotificationService.class);
    OrderService svc = new OrderService(orders, lines, payments, history, mock(ProductVariantRepository.class),
        mock(ProductRepository.class), mock(CouponRepository.class), mock(ShipmentRepository.class), mock(CartItemRepository.class),
        users, mock(CatalogService.class), current, notifications, mock(CouponWalletService.class), mock(InventoryLedger.class));
    Order o = new Order();
    private final LoyaltyLedger loyalty = mock(LoyaltyLedger.class);

    @BeforeEach
    void setup() {
        org.springframework.test.util.ReflectionTestUtils.setField(svc, "loyalty", loyalty);
        o.setId(1L);
        o.setCustomerId(2L);
        o.setOrderCode("TEST");
        o.setPaymentMethod("MOMO");
        o.setInventoryDeducted(false);
        o.setTotalAmount(new BigDecimal("4700000"));
        when(orders.lockById(1L)).thenReturn(Optional.of(o));
        when(payments.lockByOrderId(1L)).thenReturn(List.of());
        when(lines.findByOrderId(1L)).thenReturn(List.of());
    }

    @Test
    void expiredUnpaidCancelsAndReleasesCouponByStatus() {
        o.setStatus("PENDING");
        o.setCreatedAt(LocalDateTime.now().minusMinutes(11));
        o.setCouponId(3L);
        Payment p = new Payment();
        p.setStatus("PENDING");
        when(payments.lockByOrderId(1L)).thenReturn(List.of(p));
        svc.expireUnpaid(1L);
        assertEquals("CANCELLED", o.getStatus());
        assertEquals("CANCELLED", p.getStatus());
        svc.expireUnpaid(1L);
        verify(history, times(1)).save(any());
    }

    @Test
    void paidOrderNotExpired() {
        o.setStatus("PENDING");
        o.setCreatedAt(LocalDateTime.now().minusMinutes(20));
        Payment p = new Payment();
        p.setStatus("PAID");
        when(payments.lockByOrderId(1L)).thenReturn(List.of(p));
        svc.expireUnpaid(1L);
        assertEquals("PENDING", o.getStatus());
    }

    @Test
    void beforeDeadlineNotExpired() {
        o.setStatus("PENDING");
        o.setCreatedAt(LocalDateTime.now().minusMinutes(5));
        svc.expireUnpaid(1L);
        assertEquals("PENDING", o.getStatus());
    }

    @Test
    void autoFinalizeExactlyOnce() {
        o.setStatus("DELIVERED");
        o.setCompletedAt(LocalDateTime.now().minusDays(8));
        svc.autoFinalize(1L);
        svc.autoFinalize(1L);
        assertNotNull(o.getFinalizedAt());
        assertTrue(o.getLoyaltyAwarded());
        verify(loyalty, times(1)).change(2L, 47, "EARN", "TEST", null);
    }

    @Test
    void unresolvedComplaintBlocksAutoFinalize() {
        o.setStatus("DELIVERED");
        o.setCompletedAt(LocalDateTime.now().minusDays(8));
        o.setComplaintAt(LocalDateTime.now().minusDays(5));
        svc.autoFinalize(1L);
        assertNull(o.getFinalizedAt());
        verify(loyalty, never()).change(anyLong(), anyInt(), anyString(), anyString(), isNull());
    }

    @Test
    void oldDeliveredAlreadyAwardedNotCreditedAgain() {
        o.setStatus("DELIVERED");
        o.setCompletedAt(LocalDateTime.now().minusDays(8));
        o.setLoyaltyAwarded(true);
        svc.autoFinalize(1L);
        assertNotNull(o.getFinalizedAt());
        verify(loyalty, never()).change(anyLong(), anyInt(), anyString(), anyString(), isNull());
    }

    @Test
    void sixDaysDoesNotFinalize() {
        o.setStatus("DELIVERED");
        o.setCompletedAt(LocalDateTime.now().minusDays(6));
        svc.autoFinalize(1L);
        assertNull(o.getFinalizedAt());
    }
}
