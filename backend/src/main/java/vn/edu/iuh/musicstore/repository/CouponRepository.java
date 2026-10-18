package vn.edu.iuh.musicstore.repository;

import org.springframework.data.jpa.repository.*;
import vn.edu.iuh.musicstore.model.Coupon;

public interface CouponRepository extends org.springframework.data.jpa.repository.JpaRepository<Coupon, Long>,
        org.springframework.data.jpa.repository.JpaSpecificationExecutor<Coupon> {
    java.util.Optional<Coupon> findByCodeIgnoreCase(String code);
}
