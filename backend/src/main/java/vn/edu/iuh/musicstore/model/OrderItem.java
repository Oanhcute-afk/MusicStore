package vn.edu.iuh.musicstore.model;

import jakarta.persistence.*;
import org.hibernate.annotations.DynamicInsert;
import java.time.*;
import java.math.BigDecimal;
import java.io.Serializable;
import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity
@DynamicInsert
@Table(name = "order_items")
public class OrderItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "variant_id", nullable = false)
    private Long variantId;

    @Column(name = "product_name", length = 250, nullable = false)
    private String productName;

    @Column(name = "sku", length = 80, nullable = false)
    private String sku;

    @Column(name = "unit_price", precision = 15, scale = 2, nullable = false)
    private BigDecimal unitPrice;

    @Column(name = "quantity", nullable = false)
    private Integer quantity;

    @Column(name = "refunded_quantity", nullable = false)
    private Integer refundedQuantity = 0;

    @Column(name = "refunded_amount", precision = 15, scale = 2, nullable = false)
    private BigDecimal refundedAmount = BigDecimal.ZERO;

    @Column(name = "warranty_months", nullable = false)
    private Integer warrantyMonths = 0;
    public Integer getRefundedQuantity() {
        return refundedQuantity == null ? 0 : refundedQuantity;
    }

    public void setRefundedQuantity(Integer n) {
        refundedQuantity = n;
    }

    public BigDecimal getRefundedAmount() {
        return refundedAmount == null ? BigDecimal.ZERO : refundedAmount;
    }

    public void setRefundedAmount(BigDecimal n) {
        refundedAmount = n;
    }

    public Integer getWarrantyMonths() {
        return warrantyMonths == null ? 0 : warrantyMonths;
    }

    public void setWarrantyMonths(Integer n) {
        warrantyMonths = n;
    }

    @Column(name = "unit_cost_at_sale", precision = 15, scale = 2, updatable = false)
    @JsonIgnore
    private BigDecimal unitCostAtSale;

    @Column(name = "cost_adjustment", precision = 15, scale = 2, nullable = false)
    @JsonIgnore
    private BigDecimal costAdjustment = BigDecimal.ZERO;

    @Column(name = "cost_unknown", nullable = false)
    @JsonIgnore
    private Boolean costUnknown = false;

    @JsonIgnore
    public BigDecimal getUnitCostAtSale() {
        return unitCostAtSale;
    }

    public void setUnitCostAtSale(BigDecimal n) {
        if (this.id != null && this.unitCostAtSale != null && (n == null || this.unitCostAtSale.compareTo(n) != 0))
            throw new IllegalStateException("Không được thay đổi giá vốn tại thời điểm bán của dòng đơn hàng đã lưu");
        unitCostAtSale = n;
    }

    @JsonIgnore
    public BigDecimal getCostAdjustment() {
        return costAdjustment == null ? BigDecimal.ZERO : costAdjustment;
    }

    public void setCostAdjustment(BigDecimal n) {
        costAdjustment = n;
    }

    @JsonIgnore
    public Boolean getCostUnknown() {
        return costUnknown;
    }

    public void setCostUnknown(Boolean n) {
        costUnknown = n;
    }

    @Column(name = "line_total", precision = 15, scale = 2, nullable = false)
    private BigDecimal lineTotal;
    public OrderItem() {}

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

    public Long getVariantId() {
        return variantId;
    }

    public void setVariantId(Long value) {
        this.variantId = value;
    }

    public String getProductName() {
        return productName;
    }

    public void setProductName(String value) {
        this.productName = value;
    }

    public String getSku() {
        return sku;
    }

    public void setSku(String value) {
        this.sku = value;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal value) {
        this.unitPrice = value;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer value) {
        this.quantity = value;
    }

    public BigDecimal getLineTotal() {
        return lineTotal;
    }

    public void setLineTotal(BigDecimal value) {
        this.lineTotal = value;
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", insertable = false, updatable = false)
    @JsonIgnore
    private Order order;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "variant_id", insertable = false, updatable = false)
    @JsonIgnore
    private ProductVariant variant;
}
