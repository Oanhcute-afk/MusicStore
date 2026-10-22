package vn.edu.iuh.musicstore.model;

import jakarta.persistence.*;
import org.hibernate.annotations.DynamicInsert;
import java.time.*;
import java.math.BigDecimal;
import java.io.Serializable;
import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity
@DynamicInsert
@Table(name = "wishlists")
@IdClass(Wishlist.WishlistId.class)
public class Wishlist {
    @Id
    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Id
    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "created_at")
    private LocalDateTime createdAt;
    @Column(name = "saved_price", precision = 15, scale = 2)
    private BigDecimal savedPrice;

    public Wishlist() {}

    public BigDecimal getSavedPrice() {
        return savedPrice;
    }

    public void setSavedPrice(BigDecimal value) {
        this.savedPrice = value;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long value) {
        this.userId = value;
    }

    public Long getProductId() {
        return productId;
    }

    public void setProductId(Long value) {
        this.productId = value;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime value) {
        this.createdAt = value;
    }

    public static class WishlistId implements Serializable {
        public Long userId;
        public Long productId;
        public WishlistId() {}

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof WishlistId x))
                return false;
            return java.util.Objects.equals(userId, x.userId) && java.util.Objects.equals(productId, x.productId);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(userId, productId);
        }
    }
}
