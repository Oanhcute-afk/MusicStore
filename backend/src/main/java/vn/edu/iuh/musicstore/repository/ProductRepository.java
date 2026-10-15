package vn.edu.iuh.musicstore.repository;

import org.springframework.data.jpa.repository.*;
import vn.edu.iuh.musicstore.model.Product;

public interface ProductRepository extends org.springframework.data.jpa.repository.JpaRepository<Product, Long>,
    org.springframework.data.jpa.repository.JpaSpecificationExecutor<Product> {
    @Query("SELECT p FROM Product p JOIN p.category c LEFT JOIN p.brand b WHERE p.id=:id AND p.isActive=true AND c.isActive=true AND (p.brandId IS NULL OR b.isActive=true)")
    java.util.Optional<Product> findVisibleById(@org.springframework.data.repository.query.Param("id") Long id);
    org.springframework.data.domain.Page<Product> findByIsActiveTrue(org.springframework.data.domain.Pageable page);
}
