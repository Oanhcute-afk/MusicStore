package vn.edu.iuh.musicstore.repository;

import org.springframework.data.jpa.repository.*;
import vn.edu.iuh.musicstore.model.OrderStatusHistory;

public interface OrderStatusHistoryRepository extends org.springframework.data.jpa.repository.JpaRepository<OrderStatusHistory,
    Long> {
    java.util.List<OrderStatusHistory> findByOrderIdOrderByChangedAtAsc(Long orderId);
}
