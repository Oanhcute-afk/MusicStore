package vn.edu.iuh.musicstore.model;

import jakarta.persistence.*;
import org.hibernate.annotations.DynamicInsert;
import java.time.*;
import java.math.BigDecimal;
import java.io.Serializable;
import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity
@DynamicInsert
@Table(name = "stock_receipt_items")
public class StockReceiptItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "receipt_id", nullable = false)
    private Long receiptId;

    @Column(name = "variant_id", nullable = false)
    private Long variantId;

    @Column(name = "quantity", nullable = false)
    private Integer quantity;

    @Column(name = "unit_cost", precision = 15, scale = 2)
    private BigDecimal unitCost;
    public StockReceiptItem() {}

    public Long getId() {
        return id;
    }

    public void setId(Long value) {
        this.id = value;
    }

    public Long getReceiptId() {
        return receiptId;
    }

    public void setReceiptId(Long value) {
        this.receiptId = value;
    }

    public Long getVariantId() {
        return variantId;
    }

    public void setVariantId(Long value) {
        this.variantId = value;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer value) {
        this.quantity = value;
    }

    public BigDecimal getUnitCost() {
        return unitCost;
    }

    public void setUnitCost(BigDecimal value) {
        this.unitCost = value;
    }
}
