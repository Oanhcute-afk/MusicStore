package vn.edu.iuh.musicstore.model;

import jakarta.persistence.*;
import org.hibernate.annotations.DynamicInsert;
import java.time.*;
import java.math.BigDecimal;
import java.io.Serializable;
import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity
@DynamicInsert
@Table(name = "user_addresses")
public class UserAddress {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "recipient_name", length = 150, nullable = false)
    private String recipientName;

    @Column(name = "recipient_phone", length = 20, nullable = false)
    private String recipientPhone;

    @Column(name = "province", length = 120, nullable = false)
    private String province;

    @Column(name = "district", length = 120)
    private String district;

    @Column(name = "ward", length = 120)
    private String ward;

    @Column(name = "address_line", length = 300, nullable = false)
    private String addressLine;

    @Column(name = "is_default")
    private Boolean isDefault;
    public UserAddress() {}

    public Long getId() {
        return id;
    }

    public void setId(Long value) {
        this.id = value;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long value) {
        this.userId = value;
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

    public String getProvince() {
        return province;
    }

    public void setProvince(String value) {
        this.province = value;
    }

    public String getDistrict() {
        return district;
    }

    public void setDistrict(String value) {
        this.district = value;
    }

    public String getWard() {
        return ward;
    }

    public void setWard(String value) {
        this.ward = value;
    }

    public String getAddressLine() {
        return addressLine;
    }

    public void setAddressLine(String value) {
        this.addressLine = value;
    }

    public Boolean getIsDefault() {
        return isDefault;
    }

    public void setIsDefault(Boolean value) {
        this.isDefault = value;
    }
}
