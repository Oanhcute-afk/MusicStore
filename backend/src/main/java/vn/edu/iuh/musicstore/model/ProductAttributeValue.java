package vn.edu.iuh.musicstore.model;

import jakarta.persistence.*;
import org.hibernate.annotations.DynamicInsert;
import java.time.*;
import java.math.BigDecimal;
import java.io.Serializable;
import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity
@DynamicInsert
@Table(name = "product_attribute_values")
@IdClass(ProductAttributeValue.ProductAttributeValueId.class)
public class ProductAttributeValue {
    @Id
    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Id
    @Column(name = "attribute_id", nullable = false)
    private Long attributeId;

    @Column(name = "attribute_value", length = 250, nullable = false)
    private String attributeValue;
    public ProductAttributeValue() {}

    public Long getProductId() {
        return productId;
    }

    public void setProductId(Long value) {
        this.productId = value;
    }

    public Long getAttributeId() {
        return attributeId;
    }

    public void setAttributeId(Long value) {
        this.attributeId = value;
    }

    public String getAttributeValue() {
        return attributeValue;
    }

    public void setAttributeValue(String value) {
        this.attributeValue = value;
    }

    public static class ProductAttributeValueId implements Serializable {
        public Long productId;
        public Long attributeId;
        public ProductAttributeValueId() {}

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof ProductAttributeValueId x))
                return false;
            return java.util.Objects.equals(productId, x.productId) && java.util.Objects.equals(attributeId,
                x.attributeId);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(productId, attributeId);
        }
    }
}
