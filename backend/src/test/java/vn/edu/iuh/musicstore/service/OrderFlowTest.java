package vn.edu.iuh.musicstore.service;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OrderFlowTest {
    @Test
    void validTransition() {
        assertTrue(OrderService.canTransition("PENDING", "CONFIRMED"));
        assertTrue(OrderService.canTransition("CONFIRMED", "PREPARING"));
        assertTrue(OrderService.canTransition("SHIPPING", "DELIVERED"));
    }

    @Test
    void invalidTransition() {
        assertFalse(OrderService.canTransition("CONFIRMED", "INFO_INVALID"));
        assertFalse(OrderService.canTransition("CANCELLED", "SHIPPING"));
        assertFalse(OrderService.canTransition("DELIVERED", "PREPARING"));
    }
}
