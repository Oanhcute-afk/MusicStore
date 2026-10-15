package vn.edu.iuh.musicstore.model;

import jakarta.persistence.*;
import org.hibernate.annotations.DynamicInsert;
import java.time.*;
import java.math.BigDecimal;
import java.io.Serializable;
import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity
@DynamicInsert
@Table(name = "category_brands")
@IdClass(CategoryBrand.CategoryBrandId.class)
public class CategoryBrand {
    @Id
    @Column(name = "category_id", nullable = false)
    private Long categoryId;

    @Id
    @Column(name = "brand_id", nullable = false)
    private Long brandId;
    public CategoryBrand() {}

    public Long getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Long value) {
        this.categoryId = value;
    }

    public Long getBrandId() {
        return brandId;
    }

    public void setBrandId(Long value) {
        this.brandId = value;
    }

    public static class CategoryBrandId implements Serializable {
        public Long categoryId;
        public Long brandId;
        public CategoryBrandId() {}

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof CategoryBrandId x))
                return false;
            return java.util.Objects.equals(categoryId, x.categoryId) && java.util.Objects.equals(brandId,
                x.brandId);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(categoryId, brandId);
        }
    }
}
