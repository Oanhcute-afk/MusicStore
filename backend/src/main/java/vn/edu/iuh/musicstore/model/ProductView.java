package vn.edu.iuh.musicstore.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** One unique anonymous-browser view per product per calendar day. */
@Entity
@Table(name = "product_views", uniqueConstraints = @UniqueConstraint(name = "uq_product_view_daily", columnNames = {
    "product_id", "visitor_token", "viewed_on"
}))
public class ProductView {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "visitor_token", length = 64, nullable = false)
    private String visitorToken;

    @Column(name = "viewed_on", nullable = false)
    private LocalDate viewedOn;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void onCreate() {
        if (viewedOn == null)
            viewedOn = LocalDate.now();
        if (createdAt == null)
            createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Long getProductId() {
        return productId;
    }

    public void setProductId(Long productId) {
        this.productId = productId;
    }

    public String getVisitorToken() {
        return visitorToken;
    }

    public void setVisitorToken(String visitorToken) {
        this.visitorToken = visitorToken;
    }

    public LocalDate getViewedOn() {
        return viewedOn;
    }

    public void setViewedOn(LocalDate viewedOn) {
        this.viewedOn = viewedOn;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
