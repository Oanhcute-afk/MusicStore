package vn.edu.iuh.musicstore.model;

import jakarta.persistence.*;
import org.hibernate.annotations.DynamicInsert;
import java.time.*;
import java.math.BigDecimal;
import java.io.Serializable;
import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity
@DynamicInsert
@Table(name = "chat_messages")
public class ChatMessage {
    @Column(name = "has_image", nullable = false)
    private Boolean hasImage = false;
    public Boolean getHasImage() { return hasImage; }
    public void setHasImage(Boolean value) { hasImage = value; }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Column(name = "staff_id")
    private Long staffId;

    @Column(name = "sender_id", nullable = false)
    private Long senderId;

    @Column(name = "round_no", nullable = false)
    private Long roundNo = 1L;

    public Long getRoundNo() {
        return roundNo;
    }

    public void setRoundNo(Long roundNo) {
        this.roundNo = roundNo;
    }

    @Column(name = "content", columnDefinition = "TEXT", nullable = false)
    private String content;

    @Column(name = "is_read")
    private Boolean isRead;

    @Column(name = "sent_at")
    private LocalDateTime sentAt;
    public ChatMessage() {}

    public Long getId() {
        return id;
    }

    public void setId(Long value) {
        this.id = value;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Long value) {
        this.customerId = value;
    }

    public Long getStaffId() {
        return staffId;
    }

    public void setStaffId(Long value) {
        this.staffId = value;
    }

    public Long getSenderId() {
        return senderId;
    }

    public void setSenderId(Long value) {
        this.senderId = value;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String value) {
        this.content = value;
    }

    public Boolean getIsRead() {
        return isRead;
    }

    public void setIsRead(Boolean value) {
        this.isRead = value;
    }

    public LocalDateTime getSentAt() {
        return sentAt;
    }

    public void setSentAt(LocalDateTime value) {
        this.sentAt = value;
    }
}
