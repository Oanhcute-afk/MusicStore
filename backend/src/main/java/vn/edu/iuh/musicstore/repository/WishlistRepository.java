package vn.edu.iuh.musicstore.repository;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.edu.iuh.musicstore.model.Wishlist;

public interface WishlistRepository extends JpaRepository<Wishlist, Wishlist.WishlistId> {
    List<Wishlist> findByUserIdOrderByCreatedAtDescProductIdDesc(Long userId);

    // Repeated or concurrent adds must not reset the original timestamp or price.
    @Modifying
    @Query(value = "INSERT INTO wishlists (user_id, product_id, created_at, saved_price) "
        + "VALUES (:userId, :productId, CURRENT_TIMESTAMP(6), :price) "
        + "ON DUPLICATE KEY UPDATE created_at = created_at", nativeQuery = true)
    int insertIfAbsent(@Param("userId") Long userId, @Param("productId") Long productId,
        @Param("price") BigDecimal price);

    @Modifying
    @Query("DELETE FROM Wishlist w WHERE w.userId = :userId AND w.productId IN :ids")
    int deleteOwned(@Param("userId") Long userId, @Param("ids") Collection<Long> ids);
}
