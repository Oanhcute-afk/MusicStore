package vn.edu.iuh.musicstore.model;

import jakarta.persistence.*;
import org.hibernate.annotations.DynamicInsert;
import java.time.*;
import java.math.BigDecimal;
import java.io.Serializable;
import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity
@DynamicInsert
@Table(name = "products")
public class Product {
    @Column(name = "shipping_group", length = 16)
    private String shippingGroup;
    public String getShippingGroup() {
        return shippingGroup;
    }

    public void setShippingGroup(String v) {
        shippingGroup = v;
    }

    @Column(name = "instrument_type", length = 60)
    private String instrumentType;
    public String getInstrumentType() {
        return instrumentType;
    }

    public void setInstrumentType(String v) {
        instrumentType = v;
    }

    @Column(name = "input_ports", length = 100)
    private String inputPorts;
    public String getInputPorts() {
        return inputPorts;
    }

    public void setInputPorts(String v) {
        inputPorts = v;
    }

    @Column(name = "output_ports", length = 100)
    private String outputPorts;
    public String getOutputPorts() {
        return outputPorts;
    }

    public void setOutputPorts(String v) {
        outputPorts = v;
    }

    @Column(name = "string_spec", length = 40)
    private String stringSpec;
    public String getStringSpec() {
        return stringSpec;
    }

    public void setStringSpec(String v) {
        stringSpec = v;
    }

    @Column(name = "mic_type", length = 20)
    private String micType;
    public String getMicType() {
        return micType;
    }

    public void setMicType(String v) {
        micType = v;
    }

    @Column(name = "phantom_power")
    private Boolean phantomPower;
    public Boolean getPhantomPower() {
        return phantomPower;
    }

    public void setPhantomPower(Boolean v) {
        phantomPower = v;
    }

    @Column(name = "warranty_months", nullable = false)
    @jakarta.validation.constraints.Min(0)
    @jakarta.validation.constraints.Max(120)
    private Integer warrantyMonths = 0;
    public Integer getWarrantyMonths() {
        return warrantyMonths == null ? 0 : warrantyMonths;
    }

    public void setWarrantyMonths(Integer n) {
        warrantyMonths = n;
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "category_id", nullable = false)
    private Long categoryId;

    @Column(name = "brand_id")
    private Long brandId;

    @Column(name = "promotion_id")
    private Long promotionId;

    @Column(name = "sku_code", length = 60, nullable = false)
    private String skuCode;

    @Column(name = "name", length = 250, nullable = false)
    private String name;

    @Column(name = "slug", length = 300, nullable = false)
    private String slug;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "material", length = 150)
    private String material;

    @Column(name = "origin", length = 100)
    private String origin;

    @Column(name = "skill_level", length = 80)
    private String skillLevel;

    @Column(name = "base_price", precision = 15, scale = 2, nullable = false)
    private BigDecimal basePrice;

    @Column(name = "main_image_url", length = 500)
    private String mainImageUrl;

    @Column(name = "audio_demo_url", length = 500)
    private String audioDemoUrl;

    @Column(name = "is_featured")
    private Boolean isFeatured;

    @Column(name = "is_active")
    private Boolean isActive;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
    public Product() {}

    public Long getId() {
        return id;
    }

    public void setId(Long value) {
        this.id = value;
    }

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

    public Long getPromotionId() {
        return promotionId;
    }

    public void setPromotionId(Long value) {
        this.promotionId = value;
    }

    public String getSkuCode() {
        return skuCode;
    }

    public void setSkuCode(String value) {
        this.skuCode = value;
    }

    public String getName() {
        return name;
    }

    public void setName(String value) {
        this.name = value;
    }

    public String getSlug() {
        return slug;
    }

    public void setSlug(String value) {
        this.slug = value;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String value) {
        this.description = value;
    }

    public String getMaterial() {
        return material;
    }

    public void setMaterial(String value) {
        this.material = value;
    }

    public String getOrigin() {
        return origin;
    }

    public void setOrigin(String value) {
        this.origin = value;
    }

    public String getSkillLevel() {
        return skillLevel;
    }

    public void setSkillLevel(String value) {
        this.skillLevel = value;
    }

    public BigDecimal getBasePrice() {
        return basePrice;
    }

    public void setBasePrice(BigDecimal value) {
        this.basePrice = value;
    }

    public String getMainImageUrl() {
        return mainImageUrl;
    }

    public void setMainImageUrl(String value) {
        this.mainImageUrl = value;
    }

    public String getAudioDemoUrl() {
        return audioDemoUrl;
    }

    public void setAudioDemoUrl(String value) {
        this.audioDemoUrl = value;
    }

    public Boolean getIsFeatured() {
        return isFeatured;
    }

    public void setIsFeatured(Boolean value) {
        this.isFeatured = value;
    }

    public Boolean getIsActive() {
        return isActive;
    }

    public void setIsActive(Boolean value) {
        this.isActive = value;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime value) {
        this.createdAt = value;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime value) {
        this.updatedAt = value;
    }
    // FK den Category / Brand, scalar column duoc dung trong DTO va form React.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id", insertable = false, updatable = false)
    @JsonIgnore
    private Category category;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "brand_id", insertable = false, updatable = false)
    @JsonIgnore
    private Brand brand;

    @OneToMany(mappedBy = "product", fetch = FetchType.LAZY)
    @JsonIgnore
    private java.util.List<ProductVariant> variants;
}
