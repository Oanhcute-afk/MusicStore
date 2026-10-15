package vn.edu.iuh.musicstore.repository;

import org.springframework.data.jpa.repository.*;
import vn.edu.iuh.musicstore.model.Order;

public interface OrderRepository extends org.springframework.data.jpa.repository.JpaRepository<Order, Long>,
    org.springframework.data.jpa.repository.JpaSpecificationExecutor<Order> {
    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Order o WHERE o.customerId=:customerId AND o.checkoutKey=:checkoutKey")
    java.util.Optional<Order> findByCustomerIdAndCheckoutKey(@org.springframework.data.repository.query.Param("customerId") Long customerId,
    @org.springframework.data.repository.query.Param("checkoutKey") String checkoutKey);
    java.util.List<Order> findByCustomerIdOrderByCreatedAtDesc(Long customerId);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("SELECT o FROM Order o WHERE o.id = :id")
    java.util.Optional<Order> lockById(@org.springframework.data.repository.query.Param("id") Long id);
    java.util.Optional<Order> findByIdAndCustomerId(Long id, Long customerId);
}
