package vn.edu.iuh.musicstore.repository;

import org.springframework.data.jpa.repository.*;
import vn.edu.iuh.musicstore.model.Review;

public interface ReviewRepository extends org.springframework.data.jpa.repository.JpaRepository<Review, Long>,
    org.springframework.data.jpa.repository.JpaSpecificationExecutor<Review> {
    java.util.List<Review> findByProductIdAndIsVisibleTrueOrderByCreatedAtDesc(Long productId);
    java.util.Optional<Review> findByOrderItemId(Long orderItemId);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select r from Review r where r.id=:id")
    java.util.Optional<Review> lockById(@org.springframework.data.repository.query.Param("id") Long id);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select r from Review r where r.orderItemId=:id")
    java.util.Optional<Review> lockByOrderItemId(@org.springframework.data.repository.query.Param("id") Long id);
}
