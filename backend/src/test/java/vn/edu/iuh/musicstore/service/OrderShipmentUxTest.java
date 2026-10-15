package vn.edu.iuh.musicstore.service;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.iuh.musicstore.model.*;
import vn.edu.iuh.musicstore.repository.*;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OrderShipmentUxTest {
    @Test
    void buyAgainRequiresFinalizedDeliveredOrder() {
        OrderRepository orders = mock(OrderRepository.class);
        OrderItemRepository lines = mock(OrderItemRepository.class);
        CartItemRepository carts = mock(CartItemRepository.class);
        CurrentUser current = mock(CurrentUser.class);
        User customer = new User();
        customer.setId(2L);
        when(current.get()).thenReturn(customer);
        OrderService service = new OrderService(orders, lines, mock(PaymentRepository.class),
            mock(OrderStatusHistoryRepository.class), mock(ProductVariantRepository.class),
            mock(ProductRepository.class), mock(CouponRepository.class), mock(ShipmentRepository.class),
            carts, mock(UserRepository.class), mock(CatalogService.class), current,
            mock(CustomerNotificationService.class), mock(CouponWalletService.class), mock(InventoryLedger.class));
        Order order = new Order();
        order.setId(1L);
        order.setCustomerId(2L);
        when(orders.findByIdAndCustomerId(1L, 2L)).thenReturn(Optional.of(order));
        for (String status : List.of("PENDING", "CONFIRMED", "PREPARING", "READY_TO_SHIP", "SHIPPING", "CANCELLED",
            "DELIVERED")) {
            order.setStatus(status);
            order.setFinalizedAt(null);
            ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> service.buyAgain(1L));
            assertEquals("Chỉ có thể mua lại đơn hàng đã hoàn tất", error.getReason());
        }
        verifyNoInteractions(lines, carts);
        order.setStatus("DELIVERED");
        order.setFinalizedAt(LocalDateTime.now());
        when(lines.findByOrderId(1L)).thenReturn(List.of());
        // Finalized order is eligible and reaches the original stock/cart logic.
        ResponseStatusException empty = assertThrows(ResponseStatusException.class, () -> service.buyAgain(1L));
        assertTrue(empty.getReason().contains("Không có sản phẩm"));
        verify(lines).findByOrderId(1L);
    }

    private Shipment shipment(long id, LocalDateTime time, long staffId) {
        Shipment s = new Shipment();
        s.setId(id);
        s.setCreatedAt(time);
        s.setAssignedStaffId(staffId);
        return s;
    }

    @Test
    void newestShipmentFirstEvenWithReusedIdAndStaffScope() {
        ShipmentRepository ships = mock(ShipmentRepository.class);
        CurrentUser current = mock(CurrentUser.class);
        User actor = new User();
        actor.setId(2L);
        actor.setRole("STAFF_LEADER");
        when(current.get()).thenReturn(actor);
        ShipmentService service = new ShipmentService(ships, mock(OrderRepository.class), mock(UserRepository.class),
            current, mock(OrderService.class), mock(CustomerNotificationService.class));
        LocalDateTime now = LocalDateTime.now();
        Shipment old = shipment(99L, now.minusDays(1), 2L);
        Shipment recreated = shipment(1L, now, 3L);
        Shipment sameTime = shipment(2L, now, 2L);
        Shipment unknownTime = shipment(100L, null, 2L);
        when(ships.findAll()).thenReturn(List.of(old, unknownTime, recreated, sameTime));
        assertEquals(List.of(sameTime, recreated, old, unknownTime), service.all());
        actor.setRole("STAFF");
        assertEquals(List.of(sameTime, old, unknownTime), service.all());
    }
}
