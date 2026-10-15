package vn.edu.iuh.musicstore.repository;

import org.springframework.data.jpa.repository.*;
import vn.edu.iuh.musicstore.model.OrderItem;

public interface OrderItemRepository extends org.springframework.data.jpa.repository.JpaRepository<OrderItem,
    Long> {
    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM OrderItem i WHERE i.orderId=:orderId ORDER BY i.id")
    java.util.List<OrderItem> lockByOrderId(@org.springframework.data.repository.query.Param("orderId") Long orderId);
    java.util.List<OrderItem> findByOrderId(Long orderId);
    java.util.List<OrderItem> findByOrderIdInOrderByIdAsc(java.util.Collection<Long> orderIds);
}
