package vn.edu.iuh.musicstore.service;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OrderUpdateMessageTest {
    @Test
    void allRequestedTransitionsHaveCustomerNotification() {
        for (String s : java.util.List.of("CONFIRMED", "PREPARING", "READY_TO_SHIP", "SHIPPING", "DELIVERED",
            "CANCELLED")) {
            var n = OrderUpdateMessage.forStatus(s, "MS-123");
            assertNotNull(n);
            assertTrue(n.message().contains("MS-123"));
        }
        assertNull(OrderUpdateMessage.forStatus("DELIVERY_FAILED", "MS-123"));
        // existing shipment handler owns this event
        assertNull(OrderUpdateMessage.forStatus("INFO_INVALID", "MS-123"));
        // existing order handler owns this event
    }

    @Test
    void caseNotificationsIdentifyTypeAndCase() {
        assertTrue(OrderUpdateMessage.forCase("RECEIVED", 3, "COMPLAINT", "MS-123").title().contains("khiếu nại"));
        assertTrue(OrderUpdateMessage.forCase("INSPECTED", 3, "WARRANTY", "MS-123").message().contains("bảo hành #3"));
        assertNull(OrderUpdateMessage.forCase("DECIDED", 3, "WARRANTY", "MS-123"));
    }
}
