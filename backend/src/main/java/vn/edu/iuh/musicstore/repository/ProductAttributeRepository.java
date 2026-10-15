package vn.edu.iuh.musicstore.repository;

import org.springframework.data.jpa.repository.*;
import vn.edu.iuh.musicstore.model.ProductAttribute;

public interface ProductAttributeRepository extends org.springframework.data.jpa.repository.JpaRepository<ProductAttribute,
    Long> {}
