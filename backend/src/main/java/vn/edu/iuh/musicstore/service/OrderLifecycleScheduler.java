package vn.edu.iuh.musicstore.service;

import org.springframework.stereotype.Component;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.jdbc.core.JdbcTemplate;
import org.slf4j.LoggerFactory;

@Component
public class OrderLifecycleScheduler {
    private final JdbcTemplate jdbc;
    private final OrderService orders;
    public OrderLifecycleScheduler(JdbcTemplate jdbc, OrderService orders) {
        this.jdbc = jdbc;
        this.orders = orders;
    }

    @Scheduled(fixedDelay = 15000, initialDelay = 10000)
    public void sweep() {
        for (Long id : jdbc.queryForList("SELECT o.id FROM orders o WHERE (o.status IN ('PENDING','INFO_INVALID') OR (o.status='CANCEL_REQUESTED' AND o.cancel_previous_status IN ('PENDING','INFO_INVALID'))) AND o.payment_method <> 'COD' AND o.created_at <= ? AND NOT EXISTS (SELECT 1 FROM payments p WHERE p.order_id=o.id AND p.status IN ('PAID','REFUND_PENDING','REFUNDED')) ORDER BY o.id LIMIT 100",
            Long.class, java.time.LocalDateTime.now().minusMinutes(10))) {
            try {
                orders.expireUnpaid(id);
            } catch (Exception e) {
                LoggerFactory.getLogger(getClass()).warn("Expire order {} failed", id, e);
            }
        }
        for (Long id : jdbc.queryForList("SELECT id FROM orders WHERE status='DELIVERED' AND finalized_at IS NULL AND completed_at <= ? AND (complaint_at IS NULL OR complaint_resolved_at IS NOT NULL) ORDER BY id LIMIT 100",
            Long.class, java.time.LocalDateTime.now().minusDays(7))) {
            try {
                orders.autoFinalize(id);
            } catch (Exception e) {
                LoggerFactory.getLogger(getClass()).warn("Finalize order {} failed", id, e);
            }
        }
    }
}
