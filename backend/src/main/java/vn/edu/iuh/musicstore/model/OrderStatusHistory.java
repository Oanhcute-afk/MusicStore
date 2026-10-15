package vn.edu.iuh.musicstore.model;

import jakarta.persistence.*;
import org.hibernate.annotations.DynamicInsert;
import java.time.*;
import java.math.BigDecimal;
import java.io.Serializable;
import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity
@DynamicInsert
@Table(name = "order_status_history")
public class OrderStatusHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "old_status", length = 25)
    private String oldStatus;

    @Column(name = "new_status", length = 25, nullable = false)
    private String newStatus;

    @Column(name = "changed_by")
    private Long changedBy;

    @Column(name = "note", length = 500)
    private String note;

    @Column(name = "changed_at")
    private LocalDateTime changedAt;
    public OrderStatusHistory() {}

    public Long getId() {
        return id;
    }

    public void setId(Long value) {
        this.id = value;
    }

    public Long getOrderId() {
        return orderId;
    }

    public void setOrderId(Long value) {
        this.orderId = value;
    }

    public String getOldStatus() {
        return oldStatus;
    }

    public void setOldStatus(String value) {
        this.oldStatus = value;
    }

    public String getNewStatus() {
        return newStatus;
    }

    public void setNewStatus(String value) {
        this.newStatus = value;
    }

    public Long getChangedBy() {
        return changedBy;
    }

    public void setChangedBy(Long value) {
        this.changedBy = value;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String value) {
        this.note = value;
    }

    public LocalDateTime getChangedAt() {
        return changedAt;
    }

    public void setChangedAt(LocalDateTime value) {
        this.changedAt = value;
    }
}
