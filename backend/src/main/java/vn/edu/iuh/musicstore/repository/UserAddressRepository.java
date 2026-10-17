package vn.edu.iuh.musicstore.repository;

import org.springframework.data.jpa.repository.*;
import vn.edu.iuh.musicstore.model.UserAddress;

public interface UserAddressRepository extends org.springframework.data.jpa.repository.JpaRepository<UserAddress,
        Long> {
    java.util.List<UserAddress> findByUserId(Long userId);
}
