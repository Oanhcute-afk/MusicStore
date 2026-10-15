package vn.edu.iuh.musicstore.repository;

import org.springframework.data.jpa.repository.*;
import vn.edu.iuh.musicstore.model.Payment;

public interface PaymentRepository extends org.springframework.data.jpa.repository.JpaRepository<Payment, Long> {
    java.util.List<Payment> findByOrderIdOrderByCreatedAtDesc(Long orderId);

    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Payment p WHERE p.orderId=:id ORDER BY p.createdAt DESC,p.id DESC")
    java.util.List<Payment> lockByOrderId(@org.springframework.data.repository.query.Param("id") Long id);
}
