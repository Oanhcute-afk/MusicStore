package vn.edu.iuh.musicstore.repository;

import org.springframework.data.jpa.repository.*;
import vn.edu.iuh.musicstore.model.ProductImage;

public interface ProductImageRepository extends org.springframework.data.jpa.repository.JpaRepository<ProductImage,
    Long> {
    java.util.List<ProductImage> findByProductIdOrderBySortOrderAscIdAsc(Long productId);
}
