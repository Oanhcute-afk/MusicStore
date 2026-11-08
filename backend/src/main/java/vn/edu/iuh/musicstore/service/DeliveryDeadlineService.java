package vn.edu.iuh.musicstore.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.slf4j.LoggerFactory;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Service
public class DeliveryDeadlineService {
    private final JdbcTemplate db;
    private final TransactionTemplate tx;
    private final CustomerNotificationService notifications;

    public DeliveryDeadlineService(JdbcTemplate db, TransactionTemplate tx, CustomerNotificationService notifications) {
        this.db = db;
        this.tx = tx;
        this.notifications = notifications;
    }

    @Scheduled(fixedDelay = 300000, initialDelay = 60000)
    public void notifyLateOrders() {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        List<Long> ids = db.queryForList("""
            SELECT id FROM orders WHERE delivery_late_notified=0 AND delivery_max_days IS NOT NULL
            AND status IN ('CONFIRMED','PREPARING','READY_TO_SHIP','SHIPPING','WAITING_REDELIVERY','DELIVERY_FAILED')
            AND DATE_ADD(DATE(created_at), INTERVAL delivery_max_days DAY) < ? ORDER BY id LIMIT 100
            """, Long.class, today);
        for (Long id : ids) {
            try {
                tx.executeWithoutResult(status -> {
                    int changed = db.update("""
                        UPDATE orders SET delivery_late_notified=1 WHERE id=? AND delivery_late_notified=0
                        AND status IN ('CONFIRMED','PREPARING','READY_TO_SHIP','SHIPPING','WAITING_REDELIVERY','DELIVERY_FAILED')
                        AND DATE_ADD(DATE(created_at), INTERVAL delivery_max_days DAY) < ?
                        """, id, today);
                    if (changed == 0) return;
                    var order = db.queryForMap("SELECT customer_id,order_code FROM orders WHERE id=?", id);
                    String code = String.valueOf(order.get("order_code"));
                    notifications.send(((Number) order.get("customer_id")).longValue(), id, "Đơn giao quá dự kiến", "Đơn " + code + " đã quá ngày giao dự kiến ban đầu. MusicStore sẽ cập nhật lịch giao.");
                    notifications.staffNotice(id, "orders", id, "Đơn giao quá dự kiến", code + " cần kiểm tra lịch giao", "STAFF_LEADER", "ADMIN");
                });
            } catch (RuntimeException e) {
                LoggerFactory.getLogger(getClass()).warn("Delivery deadline check failed for order {}", id, e);
            }
        }
    }
}
