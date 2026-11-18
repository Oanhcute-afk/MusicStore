package vn.edu.iuh.musicstore.model;

import jakarta.persistence.*;
import org.hibernate.annotations.DynamicInsert;
import java.time.*;
import java.math.BigDecimal;
import java.io.Serializable;
import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity
@DynamicInsert
@Table(name = "orders")
public class Order {
    @Column(name = "loyalty_bonus_percent")
    private Integer loyaltyBonusPercent;
    @Column(name = "loyalty_tier", length = 20)
    private String loyaltyTier;
    @Column(name = "loyalty_shipping_discount", precision = 15, scale = 2)
    private BigDecimal loyaltyShippingDiscount;
    public Integer getLoyaltyBonusPercent() { return loyaltyBonusPercent; }
    public void setLoyaltyBonusPercent(Integer value) { loyaltyBonusPercent = value; }
    public String getLoyaltyTier() { return loyaltyTier; }
    public void setLoyaltyTier(String value) { loyaltyTier = value; }
    public BigDecimal getLoyaltyShippingDiscount() { return loyaltyShippingDiscount; }
    public void setLoyaltyShippingDiscount(BigDecimal value) { loyaltyShippingDiscount = value; }

    @Column(name = "delivery_window", length = 20)
    private String deliveryWindow;
    public String getDeliveryWindow() { return deliveryWindow; }
    public void setDeliveryWindow(String value) { deliveryWindow = value; }

    @Column(name = "processing_staff_id")
    private Long processingStaffId;

    public Long getProcessingStaffId() { return processingStaffId; }
    public void setProcessingStaffId(Long value) { processingStaffId = value; }

    @Column(name = "loyalty_spend_per_point", precision = 15, scale = 2)
    private BigDecimal loyaltySpendPerPoint;
    public BigDecimal getLoyaltySpendPerPoint() {
        return loyaltySpendPerPoint;
    }

    public void setLoyaltySpendPerPoint(BigDecimal v) {
        loyaltySpendPerPoint = v;
    }

    @Column(name = "shipping_region", length = 12)
    private String shippingRegion;

    @Column(name = "shipping_province", length = 120)
    private String shippingProvince;
    public String getShippingProvince() {
        return shippingProvince;
    }

    public void setShippingProvince(String v) {
        shippingProvince = v;
    }

    @Column(name = "delivery_min_days")
    private Integer deliveryMinDays;

    @Column(name = "delivery_max_days")
    private Integer deliveryMaxDays;

    @Column(name = "shipping_policy_snapshot", columnDefinition = "TEXT")
    private String shippingPolicySnapshot;
    public String getShippingRegion() {
        return shippingRegion;
    }

    public void setShippingRegion(String v) {
        shippingRegion = v;
    }

    public Integer getDeliveryMinDays() {
        return deliveryMinDays;
    }

    public void setDeliveryMinDays(Integer v) {
        deliveryMinDays = v;
    }

    public Integer getDeliveryMaxDays() {
        return deliveryMaxDays;
    }

    public void setDeliveryMaxDays(Integer v) {
        deliveryMaxDays = v;
    }

    public String getShippingPolicySnapshot() {
        return shippingPolicySnapshot;
    }

    public void setShippingPolicySnapshot(String v) {
        shippingPolicySnapshot = v;
    }


    @Column(name = "cancel_request_origin", length = 20)
    private String cancelRequestOrigin;

    public String getCancelRequestOrigin() {
        return cancelRequestOrigin;
    }

    public void setCancelRequestOrigin(String value) {
        this.cancelRequestOrigin = value;
    }

    @Column(name = "cancel_previous_status", length = 25)
    private String cancelPreviousStatus;

    public String getCancelPreviousStatus() {
        return cancelPreviousStatus;
    }

    public void setCancelPreviousStatus(String value) {
        this.cancelPreviousStatus = value;
    }

    @Column(name = "cancel_request_reason", length = 500)
    private String cancelRequestReason;

    public String getCancelRequestReason() {
        return cancelRequestReason;
    }

    public void setCancelRequestReason(String value) {
        this.cancelRequestReason = value;
    }

    @Column(name = "cancel_requested_by")
    private Long cancelRequestedBy;

    public Long getCancelRequestedBy() {
        return cancelRequestedBy;
    }

    public void setCancelRequestedBy(Long value) {
        this.cancelRequestedBy = value;
    }

    @Column(name = "cancel_requested_at")
    private LocalDateTime cancelRequestedAt;

    public LocalDateTime getCancelRequestedAt() {
        return cancelRequestedAt;
    }

    public void setCancelRequestedAt(LocalDateTime value) {
        this.cancelRequestedAt = value;
    }

    @Column(name = "cancel_decided_by")
    private Long cancelDecidedBy;

    public Long getCancelDecidedBy() {
        return cancelDecidedBy;
    }

    public void setCancelDecidedBy(Long value) {
        this.cancelDecidedBy = value;
    }

    @Column(name = "cancel_decided_at")
    private LocalDateTime cancelDecidedAt;

    public LocalDateTime getCancelDecidedAt() {
        return cancelDecidedAt;
    }

    public void setCancelDecidedAt(LocalDateTime value) {
        this.cancelDecidedAt = value;
    }

    @Column(name = "cancel_decision", length = 20)
    private String cancelDecision;

    public String getCancelDecision() {
        return cancelDecision;
    }

    public void setCancelDecision(String value) {
        this.cancelDecision = value;
    }

    @Column(name = "cancel_decision_note", length = 500)
    private String cancelDecisionNote;

    public String getCancelDecisionNote() {
        return cancelDecisionNote;
    }

    public void setCancelDecisionNote(String value) {
        this.cancelDecisionNote = value;
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @JsonIgnore
    @Column(name = "checkout_key", length = 36)
    private String checkoutKey;

    @JsonIgnore
    @Column(name = "checkout_hash", length = 64)
    private String checkoutHash;

    @Column(name = "refunded_amount", precision = 15, scale = 2, nullable = false)
    private BigDecimal refundedAmount = BigDecimal.ZERO;

    @JsonIgnore
    public String getCheckoutKey() {
        return checkoutKey;
    }

    public void setCheckoutKey(String key) {
        checkoutKey = key;
    }

    @JsonIgnore
    public String getCheckoutHash() {
        return checkoutHash;
    }

    public void setCheckoutHash(String hash) {
        checkoutHash = hash;
    }

    public BigDecimal getRefundedAmount() {
        return refundedAmount == null ? BigDecimal.ZERO : refundedAmount;
    }

    public void setRefundedAmount(BigDecimal amount) {
        refundedAmount = amount;
    }

    @Column(name = "order_code", length = 40, nullable = false)
    private String orderCode;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Column(name = "coupon_id")
    private Long couponId;

    @Column(name = "handled_by")
    private Long handledBy;

    @Column(name = "recipient_name", length = 150, nullable = false)
    private String recipientName;

    @Column(name = "recipient_phone", length = 20, nullable = false)
    private String recipientPhone;

    @Column(name = "shipping_address", length = 500, nullable = false)
    private String shippingAddress;

    @Column(name = "customer_note", length = 1000)
    private String customerNote;

    @Column(name = "subtotal", precision = 15, scale = 2, nullable = false)
    private BigDecimal subtotal;

    @Column(name = "discount_amount", precision = 15, scale = 2)
    private BigDecimal discountAmount;

    @Column(name = "shipping_fee", precision = 15, scale = 2)
    private BigDecimal shippingFee;

    @Column(name = "total_amount", precision = 15, scale = 2, nullable = false)
    private BigDecimal totalAmount;

    @Column(name = "status", length = 25)
    private String status;

    @Column(name = "inventory_deducted", nullable = false)
    private Boolean inventoryDeducted;

    @Column(name = "payment_method", length = 20, nullable = false)
    private String paymentMethod;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Column(name = "cancel_reason", length = 500)
    private String cancelReason;

    @Column(name = "customer_confirmed_at")
    private LocalDateTime customerConfirmedAt;
    public LocalDateTime getCustomerConfirmedAt() {
        return customerConfirmedAt;
    }

    public void setCustomerConfirmedAt(LocalDateTime value) {
        this.customerConfirmedAt = value;
    }

    @Column(name = "loyalty_awarded", nullable = false)
    private Boolean loyaltyAwarded = false;

    @Column(name = "finalized_at")
    private LocalDateTime finalizedAt;

    @Column(name = "complaint_reason", length = 1000)
    private String complaintReason;

    @Column(name = "complaint_at")
    private LocalDateTime complaintAt;

    @Column(name = "complaint_resolved_at")
    private LocalDateTime complaintResolvedAt;
    public Boolean getLoyaltyAwarded() {
        return loyaltyAwarded;
    }

    public void setLoyaltyAwarded(Boolean v) {
        loyaltyAwarded = v;
    }

    public LocalDateTime getFinalizedAt() {
        return finalizedAt;
    }

    public void setFinalizedAt(LocalDateTime v) {
        finalizedAt = v;
    }

    public String getComplaintReason() {
        return complaintReason;
    }

    public void setComplaintReason(String v) {
        complaintReason = v;
    }

    public LocalDateTime getComplaintAt() {
        return complaintAt;
    }

    public void setComplaintAt(LocalDateTime v) {
        complaintAt = v;
    }

    public LocalDateTime getComplaintResolvedAt() {
        return complaintResolvedAt;
    }

    public void setComplaintResolvedAt(LocalDateTime v) {
        complaintResolvedAt = v;
    }

    @Column(name = "order_source", nullable = false, length = 12)
    private String orderSource = "CART";
    public String getOrderSource() {
        return orderSource;
    }

    public void setOrderSource(String value) {
        orderSource = value;
    }

    public Order() {}

    public Long getId() {
        return id;
    }

    public void setId(Long value) {
        this.id = value;
    }

    public String getOrderCode() {
        return orderCode;
    }

    public void setOrderCode(String value) {
        this.orderCode = value;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Long value) {
        this.customerId = value;
    }

    public Long getCouponId() {
        return couponId;
    }

    public void setCouponId(Long value) {
        this.couponId = value;
    }

    public Long getHandledBy() {
        return handledBy;
    }

    public void setHandledBy(Long value) {
        this.handledBy = value;
    }

    public String getRecipientName() {
        return recipientName;
    }

    public void setRecipientName(String value) {
        this.recipientName = value;
    }

    public String getRecipientPhone() {
        return recipientPhone;
    }

    public void setRecipientPhone(String value) {
        this.recipientPhone = value;
    }

    public String getShippingAddress() {
        return shippingAddress;
    }

    public void setShippingAddress(String value) {
        this.shippingAddress = value;
    }

    public String getCustomerNote() {
        return customerNote;
    }

    public void setCustomerNote(String value) {
        this.customerNote = value;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public void setSubtotal(BigDecimal value) {
        this.subtotal = value;
    }

    public BigDecimal getDiscountAmount() {
        return discountAmount;
    }

    public void setDiscountAmount(BigDecimal value) {
        this.discountAmount = value;
    }

    public BigDecimal getShippingFee() {
        return shippingFee;
    }

    public void setShippingFee(BigDecimal value) {
        this.shippingFee = value;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal value) {
        this.totalAmount = value;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String value) {
        this.status = value;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String value) {
        this.paymentMethod = value;
    }

    public Boolean getInventoryDeducted() {
        return inventoryDeducted;
    }

    public void setInventoryDeducted(Boolean value) {
        this.inventoryDeducted = value;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime value) {
        this.createdAt = value;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime value) {
        this.completedAt = value;
    }

    public LocalDateTime getCancelledAt() {
        return cancelledAt;
    }

    public void setCancelledAt(LocalDateTime value) {
        this.cancelledAt = value;
    }

    public String getCancelReason() {
        return cancelReason;
    }

    public void setCancelReason(String value) {
        this.cancelReason = value;
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id", insertable = false, updatable = false)
    @JsonIgnore
    private User customer;

    @OneToMany(mappedBy = "order", fetch = FetchType.LAZY)
    @JsonIgnore
    private java.util.List<OrderItem> items;
}
