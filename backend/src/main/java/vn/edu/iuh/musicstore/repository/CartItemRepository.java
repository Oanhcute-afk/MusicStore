package vn.edu.iuh.musicstore.repository;

import org.springframework.data.jpa.repository.*;
import vn.edu.iuh.musicstore.model.CartItem;

public interface CartItemRepository extends org.springframework.data.jpa.repository.JpaRepository<CartItem,
    Long> {
    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CartItem c where c.userId=:userId and c.variantId=:variantId")
    java.util.Optional<CartItem> lockByUserAndVariant(@org.springframework.data.repository.query.Param("userId") Long userId,
    @org.springframework.data.repository.query.Param("variantId") Long variantId);
    java.util.List<CartItem> findByUserId(Long userId);
    java.util.List<CartItem> findByGuestToken(String guestToken);
    java.util.Optional<CartItem> findByUserIdAndVariantId(Long userId, Long variantId);
    java.util.Optional<CartItem> findByGuestTokenAndVariantId(String guestToken, Long variantId);
}
