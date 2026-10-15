package vn.edu.iuh.musicstore.repository;

import org.springframework.data.jpa.repository.*;
import vn.edu.iuh.musicstore.model.ProductAttributeValue;

public interface ProductAttributeValueRepository extends org.springframework.data.jpa.repository.JpaRepository<ProductAttributeValue,
    ProductAttributeValue.ProductAttributeValueId> {
    java.util.List<ProductAttributeValue> findByProductId(Long productId);
}
