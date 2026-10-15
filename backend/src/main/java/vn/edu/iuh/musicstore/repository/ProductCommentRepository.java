package vn.edu.iuh.musicstore.repository;

import org.springframework.data.jpa.repository.*;
import vn.edu.iuh.musicstore.model.ProductComment;

public interface ProductCommentRepository extends org.springframework.data.jpa.repository.JpaRepository<ProductComment,
    Long> {
    java.util.List<ProductComment> findByProductIdAndIsVisibleTrueOrderByCreatedAtAsc(Long productId);
}
