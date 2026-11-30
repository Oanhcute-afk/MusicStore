package vn.edu.iuh.musicstore.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.model.*;
import vn.edu.iuh.musicstore.service.ErrorUtil;
import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/admin/manage")
public class AdminManageController {
    @org.springframework.beans.factory.annotation.Autowired
    private vn.edu.iuh.musicstore.service.AuditLog audit;

    @org.springframework.beans.factory.annotation.Autowired
    private vn.edu.iuh.musicstore.service.CatalogQuality quality;

    @GetMapping("/products/{id}/quality")
    public Object quality(@PathVariable Long id) {
        return quality.check(id);
    }

    @GetMapping("/catalog-quality")
    public Object qualityOverview(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "") String filter,
    @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return quality.overview(q, filter, page, size);
    }

    @PersistenceContext
    private EntityManager em;
    private final ObjectMapper mapper;
    public AdminManageController(ObjectMapper mapper) {
        this.mapper = mapper;
    }
    // Chỉ ADMIN truy cập; danh sách trắng ngăn truy vấn tên Entity tùy ý.
    private static final Map<String, Class<?>> TYPES = Map.ofEntries(Map.entry("products", Product.class),
        Map.entry("variants",
        ProductVariant.class), Map.entry("categories", Category.class), Map.entry("brands", Brand.class), Map.entry("images",
        ProductImage.class),
        Map.entry("attributes", ProductAttribute.class), Map.entry("promotions", Promotion.class), Map.entry("coupons",
        Coupon.class),
        Map.entry("article-categories", ArticleCategory.class), Map.entry("articles", Article.class), Map.entry("reviews",
        Review.class),
        Map.entry("comments", ProductComment.class));
    private Class<?> type(String key) {
        Class<?> c = TYPES.get(key);
        if (c == null)
            throw ErrorUtil.notFound("Nhóm dữ liệu không hợp lệ");
        return c;
    }

    @GetMapping("/{resource}")
    @Transactional(readOnly = true)
    public Object all(@PathVariable String resource) {
        Class<?> clazz = type(resource);
        return em.createQuery("SELECT x FROM " + clazz.getSimpleName() + " x", clazz).setMaxResults(500).getResultList();
    }

    @GetMapping("/{resource}/{id}")
    @Transactional(readOnly = true)
    public Object one(@PathVariable String resource, @PathVariable Long id) {
        Object entity = em.find(type(resource), id);
        if (entity == null)
            throw ErrorUtil.notFound("Không tìm thấy dữ liệu");
        return entity;
    }

    @PostMapping("/{resource}")
    @Transactional
    public Object create(@PathVariable String resource, @RequestBody Map<String, Object> data) {
        if ("reviews".equals(resource))
            throw ErrorUtil.bad("Sử dụng quản lý đánh giá");
        Class<?> clazz = type(resource);
        Map<String, Object> clean = new HashMap<>(data);
        clean.remove("id");
        if (clazz == ProductVariant.class && clean.containsKey("stockQuantity"))
            throw ErrorUtil.bad("Biến thể mới có tồn 0; nhập kho hoặc điều chỉnh tại mục Kho & lịch sử");
        Object entity = mapper.convertValue(clean, clazz);
        if (entity instanceof ProductVariant v) {
            v.setStockQuantity(0);
            if (v.getUnitCost() == null && v.getPrice() != null)
                v.setUnitCost(v.getPrice().setScale(0, java.math.RoundingMode.HALF_UP));
        }
        validateAmounts(entity);
        if (entity instanceof Coupon c)
            validateCoupon(c, null);
        if (entity instanceof Article a) {
            validateArticle(a);
            if (a.getStatus() == null)
                a.setStatus("DRAFT");
            if (a.getCreatedAt() == null)
                a.setCreatedAt(LocalDateTime.now());
            if ("PUBLISHED".equals(a.getStatus()) && a.getPublishedAt() == null)
                a.setPublishedAt(LocalDateTime.now());
        }
        if (entity instanceof Product p) {
            p.setIsActive(false);
            if (p.getCreatedAt() == null)
                p.setCreatedAt(LocalDateTime.now());
        }
        em.persist(entity);
        em.flush();
        em.refresh(entity);
        Object key = em.getEntityManagerFactory().getPersistenceUnitUtil().getIdentifier(entity);
        audit.record("CREATE", resource, key instanceof Number n ? n.longValue() : null, Map.of(), audit.snapshot(entity));
        return entity;
    }

    @PutMapping("/{resource}/{id}")
    @Transactional
    public Object update(@PathVariable String resource, @PathVariable Long id, @RequestBody Map<String, Object> data) {
        if ("reviews".equals(resource))
            throw ErrorUtil.bad("Sử dụng quản lý đánh giá");
        Object entity = em.find(type(resource), id, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        if (entity == null)
            throw ErrorUtil.notFound("Không tìm thấy dữ liệu");
        if (entity instanceof Coupon && em.createNativeQuery("SELECT COUNT(*) FROM loyalty_rewards WHERE coupon_id=?1")
            .setParameter(1, id).getSingleResult() instanceof Number n && n.longValue() > 0)
            throw ErrorUtil.bad("Coupon thành viên được quản lý tại Khách hàng thân thiết. Tạo phần thưởng mới nếu cần đổi điều kiện; không sửa quyền lợi đã cấp.");
        Map<String, Object> clean = new HashMap<>(data);
        clean.remove("id");
        if (entity instanceof ProductVariant v) {
            if (clean.containsKey("stockQuantity"))
                throw ErrorUtil.bad("Điều chỉnh tồn kho tại mục Kho & lịch sử");
            if (clean.containsKey("productId") && !Objects.toString(v.getProductId()).equals(Objects.toString(clean.get("productId"))))
                throw ErrorUtil.bad("Không chuyển biến thể sang sản phẩm khác");
        }
        boolean publishing = entity instanceof Product p && !Boolean.TRUE.equals(p.getIsActive());
        var before = audit.snapshot(entity);
        try {
            mapper.updateValue(entity, clean);
        } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
            throw ErrorUtil.bad("Dữ liệu chỉnh sửa không hợp lệ");
        }
        validateAmounts(entity);
        if (entity instanceof Article a)
            validateArticle(a);
        if (entity instanceof Coupon c)
            validateCoupon(c, id);
        if (entity instanceof Article a && "PUBLISHED".equals(a.getStatus()) && a.getPublishedAt() == null)
            a.setPublishedAt(LocalDateTime.now());
        if (entity instanceof Product p)
            p.setUpdatedAt(LocalDateTime.now());
        em.flush();
        if (publishing && entity instanceof Product p && Boolean.TRUE.equals(p.getIsActive()))
            quality.requirePublishable(id);
        audit.record("UPDATE", resource, id, before, audit.snapshot(entity));
        return entity;
    }

    private void validateAmounts(Object entity) {
        if (entity instanceof Product p) {
            vn.edu.iuh.musicstore.service.InstrumentTaxonomy.validate(p);
            if (p.getShippingGroup() == null || p.getShippingGroup().isBlank())
                p.setShippingGroup(vn.edu.iuh.musicstore.service.ShippingRules.group(p));
            if (!Set.of("SMALL", "REGULAR", "LARGE", "BULKY", "SPECIAL").contains(p.getShippingGroup()))
                throw ErrorUtil.bad("Nhóm vận chuyển không hợp lệ");
            nonnegative(p.getBasePrice(), "Giá gốc");
            if (p.getWarrantyMonths() < 0 || p.getWarrantyMonths() > 120)
                throw ErrorUtil.bad("Bảo hành từ 0 đến 120 tháng");
            p.setWarrantyMonths(p.getWarrantyMonths());
        }
        if (entity instanceof ProductVariant v) {
            nonnegative(v.getPrice(), "Giá biến thể");
            if (v.getUnitCost() != null)
                nonnegative(v.getUnitCost(), "Giá vốn");
            if (v.getStockQuantity() == null)
                v.setStockQuantity(0);
            if (v.getStockQuantity() < 0)
                throw ErrorUtil.bad("Tồn kho không được âm");
        }
        if (entity instanceof Promotion p) {
            if (p.getDiscountValue() == null || p.getDiscountValue().signum() <= 0 || !Set.of("FIXED", "PERCENT").contains(Objects.toString(p.getDiscountType(),
                "")) || "PERCENT".equals(p.getDiscountType()) && p.getDiscountValue().compareTo(java.math.BigDecimal.valueOf(100)) > 0
                || p.getStartAt() == null || p.getEndAt() == null || !p.getEndAt().isAfter(p.getStartAt()))
                throw ErrorUtil.bad("Giá trị hoặc thời hạn khuyến mãi không hợp lệ");
        }
        if (entity instanceof Coupon c) {
            if (c.getMinOrderAmount() == null)
                c.setMinOrderAmount(java.math.BigDecimal.ZERO);
            nonnegative(c.getMinOrderAmount(), "Đơn tối thiểu");
            if (c.getMaxDiscount() != null)
                nonnegative(c.getMaxDiscount(), "Giảm tối đa");
            if (c.getUsageLimit() != null && c.getUsageLimit() <= 0)
                throw ErrorUtil.bad("Số lượt sử dụng phải lớn hơn 0");
        }
    }

    private void nonnegative(java.math.BigDecimal n, String label) {
        if (n == null || n.signum() < 0)
            throw ErrorUtil.bad(label + " không được âm hoặc bỏ trống");
    }

    private void validateCoupon(Coupon c, Long ignoreId) {
        if (c.getCode() == null || c.getCode().trim().isEmpty() || !c.getCode().trim().matches("[A-Za-z0-9_-]{3,40}"))
            throw ErrorUtil.bad("Mã giảm giá cần 3–40 ký tự chữ, số, _ hoặc -");
        c.setCode(c.getCode().trim().toUpperCase(Locale.ROOT));
        if (c.getDiscountType() == null || !Set.of("PERCENT", "FIXED").contains(c.getDiscountType())
            || c.getDiscountValue() == null || c.getDiscountValue().signum() <= 0
            || "PERCENT".equals(c.getDiscountType()) && c.getDiscountValue().compareTo(new java.math.BigDecimal("100")) > 0
            || c.getStartAt() == null || c.getEndAt() == null || !c.getEndAt().isAfter(c.getStartAt()))
            throw ErrorUtil.bad("Loại, giá trị hoặc thời hạn coupon không hợp lệ");
        for (Coupon existing : em.createQuery("SELECT c FROM Coupon c", Coupon.class).getResultList()) {
            if (!Objects.equals(existing.getId(), ignoreId) && c.getCode().equalsIgnoreCase(existing.getCode()))
                throw ErrorUtil.bad("Mã giảm giá đã tồn tại, vui lòng chọn mã khác");
        }
    }

    private void validateArticle(Article a) {
        if (a.getCategoryId() == null || a.getAuthorId() == null || a.getTitle() == null || a.getTitle().isBlank()
            || a.getSlug() == null || a.getSlug().isBlank() || a.getContent() == null || a.getContent().isBlank()) {
            throw ErrorUtil.bad("Bài viết cần có danh mục, tác giả, tiêu đề, đường dẫn và nội dung");
        }
        if (a.getTitle().length() > 250 || a.getSlug().length() > 300)
            throw ErrorUtil.bad("Tiêu đề hoặc đường dẫn quá dài");
        if (a.getStatus() != null && !Set.of("DRAFT", "PUBLISHED", "HIDDEN").contains(a.getStatus()))
            throw ErrorUtil.bad("Trạng thái bài viết không hợp lệ");
    }

    @DeleteMapping("/{resource}/{id}")
    @Transactional
    public Object delete(@PathVariable String resource, @PathVariable Long id) {
        Object e = em.find(type(resource), id, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        if (e == null)
            throw ErrorUtil.notFound("Không tìm thấy dữ liệu");
        if (e instanceof Coupon && ((Number) em.createNativeQuery("SELECT COUNT(*) FROM loyalty_rewards WHERE coupon_id=?1")
            .setParameter(1, id).getSingleResult()).longValue() > 0)
            throw ErrorUtil.bad("Tắt đổi mới tại Khách hàng thân thiết; không xóa voucher thành viên");
        audit.record("DELETE_OR_HIDE", resource, id, audit.snapshot(e), Map.of("action", "DELETE_OR_HIDE"));
        if (e instanceof ProductVariant v) {
            v.setIsActive(false);
            return Map.of("message", "Đã ẩn biến thể, giữ lịch sử kho");
        }
        if (e instanceof Product p) {
            p.setIsActive(false);
            return Map.of("message", "Đã ẩn sản phẩm, giữ lịch sử đơn hàng");
        }
        if (e instanceof Category c) {
            c.setIsActive(false);
            return Map.of("message", "Đã ẩn danh mục");
        }
        if (e instanceof Brand b) {
            b.setIsActive(false);
            return Map.of("message", "Đã ẩn thương hiệu");
        }
        if (e instanceof Review r) {
            r.setIsVisible(false);
            return Map.of("message", "Đã ẩn đánh giá");
        }
        if (e instanceof ProductComment c) {
            c.setIsVisible(false);
            return Map.of("message", "Đã ẩn bình luận");
        }
        try {
            em.remove(e);
            em.flush();
            return Map.of("message", "Đã xóa");
        } catch (Exception err) {
            throw ErrorUtil.bad("Không thể xóa vì đã có dữ liệu liên quan; vui lòng ẩn thay vì xóa");
        }
    }
}
