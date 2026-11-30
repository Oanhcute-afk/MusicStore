package vn.edu.iuh.musicstore.repository;

import org.springframework.data.jpa.repository.*;
import vn.edu.iuh.musicstore.model.ProductVariant;

public interface ProductVariantRepository extends org.springframework.data.jpa.repository.JpaRepository<ProductVariant,
    Long>, org.springframework.data.jpa.repository.JpaSpecificationExecutor<ProductVariant> {
    java.util.List<ProductVariant> findByProductId(Long productId);
    java.util.List<ProductVariant> findByProductIdInAndIsActiveTrue(java.util.Collection<Long> ids);
    java.util.Optional<ProductVariant> findBySkuIgnoreCase(String sku);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select v from ProductVariant v where v.id=:id")
    java.util.Optional<ProductVariant> lockById(@org.springframework.data.repository.query.Param("id") Long id);
}
