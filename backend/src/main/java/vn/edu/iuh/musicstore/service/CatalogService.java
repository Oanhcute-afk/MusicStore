package vn.edu.iuh.musicstore.service;

import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import vn.edu.iuh.musicstore.model.*;
import vn.edu.iuh.musicstore.repository.*;
import jakarta.persistence.criteria.Predicate;
import java.math.*;
import java.time.*;
import java.util.*;

@Service
public class CatalogService {
    private final ProductRepository products;
    private final ProductVariantRepository variants;
    private final ProductImageRepository images;
    private final ProductAttributeValueRepository values;
    private final ProductAttributeRepository attrs;
    private final PromotionRepository promotions;
    private final ReviewRepository reviews;
    private final BrandRepository brands;
    private final CategoryRepository categories;
    private final org.springframework.jdbc.core.JdbcTemplate db;
    public CatalogService(ProductRepository products, ProductVariantRepository variants, ProductImageRepository images,
        ProductAttributeValueRepository values,
        ProductAttributeRepository attrs, PromotionRepository promotions, ReviewRepository reviews,
        BrandRepository brands, CategoryRepository categories, org.springframework.jdbc.core.JdbcTemplate db) {
        this.products = products;
        this.variants = variants;
        this.images = images;
        this.values = values;
        this.attrs = attrs;
        this.promotions = promotions;
        this.reviews = reviews;
        this.brands = brands;
        this.categories = categories;
        this.db = db;
    }
    /** Effective catalog visibility: hiding a parent must not overwrite the product's own flag. */
    public boolean isVisible(Product p) {
        return p != null && Boolean.TRUE.equals(p.getIsActive()) && p.getCategoryId() != null
            && categories.findById(p.getCategoryId()).filter(c -> Boolean.TRUE.equals(c.getIsActive())).isPresent()
            && (p.getBrandId() == null || brands.findById(p.getBrandId()).filter(b -> Boolean.TRUE.equals(b.getIsActive()))
            .isPresent());
    }

    public static Specification<Product> visibleProducts() {
        return (root, query, cb) -> cb.and(cb.isTrue(root.get("isActive")),
            cb.isTrue(root.join("category").get("isActive")),
            cb.or(cb.isNull(root.get("brandId")), cb.isTrue(root.join("brand", jakarta.persistence.criteria.JoinType.LEFT)
            .get("isActive"))));
    }

    public BigDecimal effectivePrice(Product p, ProductVariant v) {
        Promotion promotion = p.getPromotionId() == null ? null : promotions.findById(p.getPromotionId()).orElse(null);
        return effectivePrice(v, promotion, LocalDateTime.now());
    }

    private BigDecimal effectivePrice(ProductVariant v, Promotion promotion, LocalDateTime now) {
        BigDecimal price = v.getPrice();
        if (price == null || price.signum() < 0)
            throw ErrorUtil.bad("Giá sản phẩm không hợp lệ");
        if (promotion != null && Boolean.TRUE.equals(promotion.getIsActive()) && !now.isBefore(promotion.getStartAt())
            && !now.isAfter(promotion.getEndAt())) {
            BigDecimal off = promotion.getDiscountType().equals("PERCENT") ? price.multiply(promotion.getDiscountValue())
                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP) : promotion.getDiscountValue();
            price = price.subtract(off).max(BigDecimal.ZERO);
        }
        return price;
    }
    /** Lightweight live facts for page AI: no images, full review entities or repeated variant/promotion reads. */
    public Map<String, Object> pageAdviceDetail(Long id) {
        Product p = products.findById(id).filter(x -> Boolean.TRUE.equals(x.getIsActive()))
            .orElseThrow(() -> ErrorUtil.notFound("Sản phẩm hiện không khả dụng"));
        Category category = categories.findById(p.getCategoryId()).filter(x -> Boolean.TRUE.equals(x.getIsActive()))
            .orElseThrow(() -> ErrorUtil.notFound("Sản phẩm hiện không khả dụng"));
        Brand brand = p.getBrandId() == null ? null : brands.findById(p.getBrandId()).filter(x -> Boolean.TRUE.equals(x.getIsActive()))
            .orElseThrow(() -> ErrorUtil.notFound("Sản phẩm hiện không khả dụng"));
        Promotion promotion = p.getPromotionId() == null ? null : promotions.findById(p.getPromotionId()).orElse(null);
        LocalDateTime now = LocalDateTime.now();
        var active = variants.findByProductId(id).stream().filter(v -> Boolean.TRUE.equals(v.getIsActive()))
            .sorted(Comparator.comparing(ProductVariant::getId)).toList();
        List<Map<String, Object>> rows = new ArrayList<>();
        BigDecimal original = null, selling = null;
        int stock = 0;
        for (var v : active) {
            BigDecimal price = effectivePrice(v, promotion, now);
            original = original == null ? v.getPrice() : original.min(v.getPrice());
            selling = selling == null ? price : selling.min(price);
            int available = v.getStockQuantity() == null ? 0 : v.getStockQuantity();
            stock += available;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", v.getId());
            row.put("name", v.getVariantName());
            row.put("sku", v.getSku());
            row.put("color", v.getColor());
            row.put("price", price);
            row.put("originalPrice", v.getPrice());
            row.put("stock", available);
            rows.add(row);
        }
        Map<String, Object> facts = new LinkedHashMap<>();
        facts.put("id", id);
        facts.put("name", p.getName());
        facts.put("brandName", brand == null ? null : brand.getName());
        facts.put("categoryName", category.getName());
        facts.put("description", p.getDescription());
        facts.put("material", p.getMaterial());
        facts.put("origin", p.getOrigin());
        facts.put("skillLevel", p.getSkillLevel());
        facts.put("warrantyMonths", p.getWarrantyMonths());
        facts.put("price", selling == null ? p.getBasePrice() : selling);
        facts.put("originalPrice", original == null ? p.getBasePrice() : original);
        facts.put("stock", stock);
        facts.put("variants", rows);
        return facts;
    }

    public Map<String, Object> summary(Product p) {
        return summary(p, variants.findByProductId(p.getId()), p.getPromotionId() == null ? null : promotions.findById(p.getPromotionId())
            .orElse(null), LocalDateTime.now());
    }

    private List<Map<String, Object>> summaries(List<Product> ps) {
        if (ps.isEmpty())
            return List.of();
        var vs = variants.findByProductIdInAndIsActiveTrue(ps.stream().map(Product::getId).toList()).stream().collect(java.util.stream.Collectors.groupingBy(ProductVariant::getProductId));
        var promoIds = ps.stream().map(Product::getPromotionId).filter(Objects::nonNull).distinct().toList();
        Map<Long, Promotion> pm = new HashMap<>();
        promotions.findAllById(promoIds).forEach(x -> pm.put(x.getId(), x));
        LocalDateTime now = LocalDateTime.now();
        return ps.stream().map(x -> summary(x, vs.getOrDefault(x.getId(), List.of()), pm.get(x.getPromotionId()),
            now)).toList();
    }

    private Map<String, Object> summary(Product p, List<ProductVariant> vs, Promotion promotion, LocalDateTime now) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", p.getId());
        map.put("name", p.getName());
        map.put("slug", p.getSlug());
        map.put("skuCode", p.getSkuCode());
        map.put("comparisonGroup", InstrumentTaxonomy.group(p.getCategoryId(), p.getInstrumentType(), p.getName(),
            p.getDescription()));
        map.put("instrumentType", p.getInstrumentType());
        map.put("categoryId", p.getCategoryId());
        map.put("brandId", p.getBrandId());
        map.put("image", p.getMainImageUrl());
        map.put("audioDemoUrl", p.getAudioDemoUrl());
        map.put("description", p.getDescription());
        map.put("material", p.getMaterial());
        map.put("origin", p.getOrigin());
        map.put("skillLevel", p.getSkillLevel());
        map.put("featured", p.getIsFeatured());
        map.put("active", p.getIsActive());
        map.put("basePrice", p.getBasePrice());
        List<ProductVariant> activeVariants = vs.stream()
            .filter(v -> Boolean.TRUE.equals(v.getIsActive())).toList();
        BigDecimal original = activeVariants.stream()
            .map(ProductVariant::getPrice).min(BigDecimal::compareTo).orElse(p.getBasePrice());
        BigDecimal selling = activeVariants.stream()
            .map(v -> effectivePrice(v, promotion, now)).min(BigDecimal::compareTo).orElse(original);
        map.put("price", selling);
        map.put("originalPrice", original);
        map.put("promotionId", selling.compareTo(original) < 0 ? p.getPromotionId() : null);
        map.put("stock", activeVariants.stream()
            .mapToInt(v -> v.getStockQuantity() == null ? 0 : v.getStockQuantity()).sum());
        return map;
    }

    public Page<Map<String, Object>> search(String q, Long category, Long brand, BigDecimal min, BigDecimal max,
        Boolean featured,
        int page, int size) {
        return search(q, category, brand, min, max, featured, null, null, null, page, size);
    }

    public Map<String, List<String>> filterOptions() {
        String scope = " FROM products p JOIN categories c ON c.id=p.category_id AND c.is_active=1 LEFT JOIN brands b ON b.id=p.brand_id ";
        String visible = " WHERE p.is_active=1 AND (p.brand_id IS NULL OR b.is_active=1) ";
        return Map.of("colors", db.queryForList("SELECT DISTINCT v.color" + scope + " JOIN product_variants v ON v.product_id=p.id AND v.is_active=1"
            + visible + " AND v.color IS NOT NULL AND TRIM(v.color)<>'' ORDER BY v.color", String.class),
            "materials", db.queryForList("SELECT DISTINCT p.material" + scope + visible + " AND p.material IS NOT NULL AND TRIM(p.material)<>'' ORDER BY p.material",
            String.class),
            "origins", db.queryForList("SELECT DISTINCT p.origin" + scope + visible + " AND p.origin IS NOT NULL AND TRIM(p.origin)<>'' ORDER BY p.origin",
            String.class));
    }
    // Giữ API cũ để các Service và Tool Calling hiện có không bị ảnh hưởng.
    public Page<Map<String, Object>> search(String q, Long category, Long brand, BigDecimal min, BigDecimal max,
        Boolean featured, String color, String material, String origin, int page, int size) {
        return search(q, category, brand, min, max, featured, color, material, origin, null, page, size);
    }

    private record PriceBand(BigDecimal minInclusive, BigDecimal maxExclusive) {}

    private static final Map<String, PriceBand> PRICE_BANDS = Map.of("under10m", new PriceBand(BigDecimal.ZERO,
        new BigDecimal("10000000")),
        "10to20m", new PriceBand(new BigDecimal("10000000"), new BigDecimal("20000000")),
        "20to40m", new PriceBand(new BigDecimal("20000000"), new BigDecimal("40000000")),
        "40to100m", new PriceBand(new BigDecimal("40000000"), new BigDecimal("100000000")),
        "100to300m", new PriceBand(new BigDecimal("100000000"), new BigDecimal("300000000")),
        "over300m", new PriceBand(new BigDecimal("300000000"), null));
    public Page<Map<String, Object>> search(String q, Long category, Long brand, BigDecimal min, BigDecimal max,
        Boolean featured, String color, String material, String origin, String priceRanges, int page, int size) {
        return search(q, category, brand, min, max, featured, color, material, origin,
            priceRanges, null, page, size);
    }
    // Giữ nguyên chữ ký để AI Tool, các Controller và Service cũ tiếp tục hoạt động.
    public Page<Map<String, Object>> search(String q, Long category, Long brand, BigDecimal min, BigDecimal max,
        Boolean featured, String color, String material, String origin, String priceRanges,
        Long promotionId, int page, int size) {
        return search(q, category, brand, min, max, featured, color, material, origin,
            priceRanges, promotionId, null, page, size);
    }
    // Sắp xếp theo giá bán THỰC TẾ (sau khuyến mãi), trước khi phân trang.
    public Page<Map<String, Object>> search(String q, Long category, Long brand, BigDecimal min, BigDecimal max,
        Boolean featured, String color, String material, String origin, String priceRanges,
        Long promotionId, String sortPrice, int page, int size) {
        return search(q, category, brand, min, max, featured, color, material, origin, priceRanges, promotionId,
            sortPrice, page, size, null, null, null);
    }

    public Page<Map<String, Object>> search(String q, Long category, Long brand, BigDecimal min, BigDecimal max,
        Boolean featured, String color, String material, String origin, String priceRanges, Long promotionId,
        String sortPrice, int page, int size, String instrumentType, Long attributeId, String attributeValue) {
        boolean technical = (instrumentType != null && !instrumentType.isBlank()) || attributeId != null;
        if (attributeId != null && (attributeValue == null || attributeValue.isBlank() || attributeValue.length() > 250))
            throw ErrorUtil.bad("Thuộc tính lọc không hợp lệ");
        if (sortPrice != null && !sortPrice.isBlank()
            && !"asc".equals(sortPrice) && !"desc".equals(sortPrice))
            throw ErrorUtil.bad("Kiểu sắp xếp giá không hợp lệ");
        List<PriceBand> selectedBands = new ArrayList<>();
        if (priceRanges != null && !priceRanges.isBlank()) {
            for (String code : priceRanges.split(",")) {
                PriceBand band = PRICE_BANDS.get(code.trim());
                if (band == null)
                    throw ErrorUtil.bad("Khoảng giá không hợp lệ");
                if (!selectedBands.contains(band))
                    selectedBands.add(band);
            }
        }
        if (selectedBands.size() > 1)
            throw ErrorUtil.bad("Chỉ được chọn một khoảng giá");
        if (min != null && min.signum() < 0 || max != null && max.signum() < 0)
            throw ErrorUtil.bad("Giá không được âm");
        if (min != null && max != null && min.compareTo(max) > 0)
            throw ErrorUtil.bad("Giá từ không được lớn hơn giá đến");
        // Đọc chương trình một lần trước khi dựng Criteria, tránh truy vấn JPA trong callback.
        boolean promotionAvailable = promotionId == null || promotions.findById(promotionId)
            .filter(pr -> Boolean.TRUE.equals(pr.getIsActive())
            && !LocalDateTime.now().isBefore(pr.getStartAt())
            && !LocalDateTime.now().isAfter(pr.getEndAt()))
            .isPresent();
        Specification<Product> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(visibleProducts().toPredicate(root, query, cb));
            // Text matching is accent-insensitive and applied before pagination below.
            if (category != null)
                predicates.add(cb.equal(root.get("categoryId"), category));
            if (brand != null)
                predicates.add(cb.equal(root.get("brandId"), brand));
            if (instrumentType != null && !instrumentType.isBlank())
                predicates.add(cb.equal(root.get("instrumentType"), instrumentType));
            if (attributeId != null) {
                var sub = query.subquery(Long.class);
                var av = sub.from(ProductAttributeValue.class);
                sub.select(av.get("productId"));
                sub.where(cb.equal(av.get("productId"), root.get("id")), cb.equal(av.get("attributeId"), attributeId),
                    cb.equal(av.get("attributeValue"), attributeValue));
                predicates.add(cb.exists(sub));
            }
            if (featured != null)
                predicates.add(cb.equal(root.get("isFeatured"), featured));
            if (promotionId != null) {
                if (!promotionAvailable)
                    predicates.add(cb.disjunction());
                else
                    predicates.add(cb.equal(root.get("promotionId"), promotionId));
            }
            if (material != null && !material.isBlank())
                predicates.add(cb.like(cb.lower(root.get("material")), "%" + material.toLowerCase(Locale.ROOT)
                    + "%"));
            if (origin != null && !origin.isBlank())
                predicates.add(cb.like(cb.lower(root.get("origin")), "%" + origin.toLowerCase(Locale.ROOT)
                    + "%"));
            if (color != null && !color.isBlank()) {
                var sub = query.subquery(Long.class);
                var vr = sub.from(ProductVariant.class);
                sub.select(vr.get("productId"));
                sub.where(cb.equal(vr.get("productId"), root.get("id")),
                    cb.isTrue(vr.get("isActive")), cb.equal(cb.lower(vr.get("color")), color.toLowerCase(Locale.ROOT)));
                predicates.add(cb.exists(sub));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);
        PageRequest pageable = PageRequest.of(safePage, safeSize);
        boolean textSearch = q != null && !q.isBlank();
        if (textSearch && q.length() > 120)
            throw ErrorUtil.bad("Từ khóa tối đa 120 ký tự");
        if (!textSearch && !technical && (min != null || max != null || !selectedBands.isEmpty() || "asc".equals(sortPrice)
            || "desc".equals(sortPrice)))
            return pricePage(category, brand, min, max, featured, color, material, origin, promotionId, promotionAvailable,
                selectedBands, sortPrice, pageable);
        if (textSearch || technical) {
            Map<Long, Integer> ranks = new HashMap<>();
            Map<Long, String> brandNames = new HashMap<>();
            if (textSearch)
                for (Brand br : brands.findAll())
                    brandNames.put(br.getId(), br.getName());
            List<Map<String, Object>> matches = new ArrayList<>();
            List<Product> candidates = new ArrayList<>();
            Map<Long, String> skuText = new HashMap<>();
            if (textSearch)
                for (var row : db.queryForList("SELECT product_id,GROUP_CONCAT(sku SEPARATOR ' ') AS skus FROM product_variants WHERE is_active=1 GROUP BY product_id"))
                    skuText.put(((Number) row.get("product_id")).longValue(), Objects.toString(row.get("skus"),
                        ""));
            for (Product product : products.findAll(spec)) {
                if (textSearch) {
                    // Prioritize name/model/SKU; brands support spelling variants such as yamha.
                    String text = product.getName() + " " + product.getSkuCode() + " " + product.getSlug()
                        + " " + brandNames.getOrDefault(product.getBrandId(), "") + " " + skuText.getOrDefault(product.getId(),
                        "") + " " + Objects.toString(product.getInstrumentType(), "") + " " + Objects.toString(product.getSkillLevel(),
                        "") + " " + Objects.toString(product.getDescription(), "");
                    String normalized = CatalogText.normalize(q).replace(" ", "");
                    boolean exact = normalized.equals(CatalogText.normalize(product.getSkuCode()).replace(" ",
                        "")) || Arrays.stream(skuText.getOrDefault(product.getId(), "").split(" ")).anyMatch(sku -> !sku.isBlank()
                        && normalized.equals(CatalogText.normalize(sku).replace(" ", "")));
                    int rank = exact ? 0 : CatalogText.score(q, text);
                    if (!exact && rank >= 0)
                        rank += 1;
                    if (rank < 0)
                        continue;
                    ranks.put(product.getId(), rank);
                }
                candidates.add(product);
            }
            if (min == null && max == null && selectedBands.isEmpty() && (sortPrice == null || sortPrice.isBlank())) {
                candidates.sort(Comparator.comparingInt((Product x) -> ranks.getOrDefault(x.getId(), 0)).thenComparing(Product::getId,
                    Comparator.reverseOrder()));
                int start = (int) Math.min(pageable.getOffset(), candidates.size());
                return new PageImpl<>(summaries(candidates.subList(start, Math.min(start + safeSize, candidates.size()))),
                    pageable, candidates.size());
            }
            for (Map<String, Object> item : summaries(candidates)) {
                BigDecimal selling = (BigDecimal) item.get("price");
                if (min != null && selling.compareTo(min) < 0 || max != null && selling.compareTo(max) > 0)
                    continue;
                if (!selectedBands.isEmpty() && selectedBands.stream().noneMatch(band -> selling.compareTo(band.minInclusive()) >= 0
                    && (band.maxExclusive() == null || selling.compareTo(band.maxExclusive()) < 0)))
                    continue;
                matches.add(item);
            }
            Comparator<Map<String, Object>> comparator;
            if ("asc".equals(sortPrice) || "desc".equals(sortPrice)) {
                comparator = Comparator.comparing(m -> (BigDecimal) m.get("price"));
                if ("desc".equals(sortPrice))
                    comparator = comparator.reversed();
            } else
                comparator = Comparator.comparingInt(m -> ranks.getOrDefault(((Number) m.get("id")).longValue(),
                    0));
            matches.sort(comparator.thenComparing(m -> -((Number) m.get("id")).longValue()));
            int start = (int) Math.min((long) safePage * safeSize, matches.size());
            return new PageImpl<>(matches.subList(start, Math.min(start + safeSize, matches.size())), pageable,
                matches.size());
        }
        var found = products.findAll(spec, PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC,
            "id")));
        return new PageImpl<>(summaries(found.getContent()), found.getPageable(), found.getTotalElements());
    }
    // Chỉ trả chương trình hiện còn hạn và đang có sản phẩm áp dụng.
    private Page<Map<String, Object>> pricePage(Long category, Long brand, BigDecimal min, BigDecimal max,
        Boolean featured, String color, String material, String origin, Long promotion, boolean promotionAvailable,
        List<PriceBand> bands, String sort, PageRequest page) {
        String sql = """
          SELECT p.id,COALESCE(v.selling,p.base_price) selling FROM products p
          JOIN categories c ON c.id=p.category_id AND c.is_active=1
          LEFT JOIN brands b ON b.id=p.brand_id
          LEFT JOIN (SELECT v.product_id,MIN(GREATEST(0,v.price-CASE WHEN pr.is_active=1 AND CURRENT_TIMESTAMP(6) BETWEEN pr.start_at AND pr.end_at THEN CASE WHEN pr.discount_type='PERCENT' THEN ROUND(v.price*pr.discount_value/100,2) ELSE pr.discount_value END ELSE 0 END)) selling
             FROM product_variants v JOIN products px ON px.id=v.product_id LEFT JOIN promotions pr ON pr.id=px.promotion_id WHERE v.is_active=1 GROUP BY v.product_id) v ON v.product_id=p.id
          WHERE p.is_active=1 AND (p.brand_id IS NULL OR b.is_active=1)
          """;
        List<Object> args = new ArrayList<>();
        if (category != null) {
            sql += " AND p.category_id=?";
            args.add(category);
        }
        if (brand != null) {
            sql += " AND p.brand_id=?";
            args.add(brand);
        }
        if (featured != null) {
            sql += " AND p.is_featured=?";
            args.add(featured);
        }
        if (promotion != null) {
            if (!promotionAvailable)
                return Page.empty(page);
            sql += " AND p.promotion_id=?";
            args.add(promotion);
        }
        if (material != null && !material.isBlank()) {
            sql += " AND LOWER(p.material) LIKE ?";
            args.add("%" + material.toLowerCase(Locale.ROOT) + "%");
        }
        if (origin != null && !origin.isBlank()) {
            sql += " AND LOWER(p.origin) LIKE ?";
            args.add("%" + origin.toLowerCase(Locale.ROOT) + "%");
        }
        if (color != null && !color.isBlank()) {
            sql += " AND EXISTS(SELECT 1 FROM product_variants cv WHERE cv.product_id=p.id AND cv.is_active=1 AND LOWER(cv.color)=?)";
            args.add(color.toLowerCase(Locale.ROOT));
        }
        String outer = "SELECT * FROM (" + sql + ") x WHERE 1=1";
        if (min != null) {
            outer += " AND selling>=?";
            args.add(min);
        }
        if (max != null) {
            outer += " AND selling<=?";
            args.add(max);
        }
        if (!bands.isEmpty()) {
            var band = bands.get(0);
            outer += " AND selling>=?";
            args.add(band.minInclusive());
            if (band.maxExclusive() != null) {
                outer += " AND selling<?";
                args.add(band.maxExclusive());
            }
        }
        long total = db.queryForObject("SELECT COUNT(*) FROM (" + outer + ") counted", Long.class, args.toArray());
        args.add(page.getPageSize());
        args.add(page.getOffset());
        String order = "asc".equals(sort) ? "selling ASC,id DESC" : "desc".equals(sort) ? "selling DESC,id DESC" : "id DESC";
        var ids = db.queryForList("SELECT id FROM (" + outer + ") selected ORDER BY " + order + " LIMIT ? OFFSET ?",
            Long.class, args.toArray());
        Map<Long, Product> found = new HashMap<>();
        products.findAllById(ids).forEach(p -> found.put(p.getId(), p));
        return new PageImpl<>(summaries(ids.stream().map(found::get).filter(Objects::nonNull).toList()), page,
            total);
    }

    public List<Map<String, Object>> activePromotions() {
        LocalDateTime now = LocalDateTime.now();
        Map<Long, List<Product>> byPromotion = new HashMap<>();
        for (Product product : products.findAll(visibleProducts())) {
            if (product.getPromotionId() != null) {
                byPromotion.computeIfAbsent(product.getPromotionId(), id -> new ArrayList<>()).add(product);
            }
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Promotion promotion : promotions.findAll()) {
            if (!Boolean.TRUE.equals(promotion.getIsActive()) || now.isBefore(promotion.getStartAt())
                || now.isAfter(promotion.getEndAt()))
                continue;
            List<Product> applied = byPromotion.getOrDefault(promotion.getId(), List.of());
            if (applied.isEmpty())
                continue;
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("id", promotion.getId());
            data.put("name", promotion.getName());
            data.put("description", promotion.getDescription());
            data.put("discountType", promotion.getDiscountType());
            data.put("discountValue", promotion.getDiscountValue());
            data.put("startAt", promotion.getStartAt());
            data.put("endAt", promotion.getEndAt());
            data.put("productCount", applied.size());
            data.put("sampleProducts", applied.stream().limit(2).map(this::summary).toList());
            result.add(data);
        }
        result.sort(Comparator.comparing(m -> ((String) m.get("name"))));
        return result;
    }
    /** One response keeps the result page and all contextual facet counts in sync. */
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public Map<String, Object> browse(Map<String, List<String>> params) {
        final CatalogFacetFilter.Selection selection;
        final Long promotionId;
        final int page, size;
        final String q = CatalogFacetFilter.single(params, "q"), sort = CatalogFacetFilter.single(params, "sortPrice");
        final String featured = CatalogFacetFilter.single(params, "featured");
        try {
            selection = CatalogFacetFilter.parse(params);
            promotionId = CatalogFacetFilter.id(CatalogFacetFilter.single(params, "promotionId"));
            String pageParam = CatalogFacetFilter.single(params, "page"), sizeParam = CatalogFacetFilter.single(params,
                "size");
            page = Math.max(0, pageParam == null ? 0 : Integer.parseInt(pageParam));
            size = Math.min(100, Math.max(1, sizeParam == null ? 12 : Integer.parseInt(sizeParam)));
            if (q != null && q.length() > 120)
                throw new IllegalArgumentException("Từ khóa tối đa 120 ký tự");
            if (sort != null && !sort.isBlank() && !Set.of("asc", "desc").contains(sort))
                throw new IllegalArgumentException("Kiểu sắp xếp giá không hợp lệ");
            if (featured != null && !featured.isBlank() && !Set.of("true", "false").contains(featured))
                throw new IllegalArgumentException("Bộ lọc nổi bật không hợp lệ");
        } catch (IllegalArgumentException ex) {
            throw ErrorUtil.bad(ex.getMessage());
        }
        var ps = products.findAll(visibleProducts());
        var ids = ps.stream().map(Product::getId).toList();
        var vs = ids.isEmpty() ? Map. < Long, List<ProductVariant>> of() : variants.findByProductIdInAndIsActiveTrue(ids)
            .stream().collect(java.util.stream.Collectors.groupingBy(ProductVariant::getProductId));
        Map<Long, Promotion> pm = new HashMap<>();
        promotions.findAllById(ps.stream().map(Product::getPromotionId).filter(Objects::nonNull).distinct().toList())
            .forEach(p -> pm.put(p.getId(), p));
        LocalDateTime now = LocalDateTime.now();
        Map<Long, String> brandNames = new HashMap<>();
        brands.findAll().forEach(b -> brandNames.put(b.getId(), b.getName()));
        Map<Long, Map<String, Set<String>>> attributes = new HashMap<>();
        Map<String, String> attributeNames = new HashMap<>();
        // One bulk query, rather than issuing a query for every filter or product.
        for (var row : db.queryForList("SELECT av.product_id,a.id AS attribute_id,a.name,av.attribute_value FROM product_attribute_values av JOIN product_attributes a ON a.id=av.attribute_id ORDER BY a.name,av.attribute_value")) {
            Long productId = ((Number) row.get("product_id")).longValue();
            String key = "attr:" + ((Number) row.get("attribute_id")).longValue();
            attributeNames.put(key, Objects.toString(row.get("name"), key));
            addFacetValue(attributes.computeIfAbsent(productId, k -> new LinkedHashMap<>()), key, Objects.toString(row.get("attribute_value"),
                ""));
        }
        List<CatalogFacetFilter.Row> rows = new ArrayList<>();
        Map<Long, Map<String, Object>> summaries = new HashMap<>();
        Map<Long, Integer> ranks = new HashMap<>();
        boolean text = q != null && !q.isBlank();
        String normalized = text ? CatalogText.normalize(q).replace(" ", "") : "";
        for (Product p : ps) {
            List<ProductVariant> active = vs.getOrDefault(p.getId(), List.of());
            Promotion promo = pm.get(p.getPromotionId());
            var item = summary(p, active, promo, now);
            summaries.put(p.getId(), item);
            boolean eligible = featured == null || featured.isBlank() || Boolean.valueOf(featured).equals(p.getIsFeatured());
            if (promotionId != null)
                eligible = eligible && promotionId.equals(p.getPromotionId()) && promo != null && Boolean.TRUE.equals(promo.getIsActive())
                    && !now.isBefore(promo.getStartAt()) && !now.isAfter(promo.getEndAt());
            if (text) {
                String skuText = active.stream().map(ProductVariant::getSku).filter(Objects::nonNull).collect(java.util.stream.Collectors.joining(" "));
                String searchable = p.getName() + " " + p.getSkuCode() + " " + p.getSlug() + " " + brandNames.getOrDefault(p.getBrandId(),
                    "") + " " + skuText + " " + Objects.toString(p.getInstrumentType(), "") + " " + Objects.toString(p.getSkillLevel(),
                    "") + " " + Objects.toString(p.getDescription(), "");
                boolean exact = normalized.equals(CatalogText.normalize(p.getSkuCode()).replace(" ", "")) || active.stream()
                    .anyMatch(v -> v.getSku() != null && normalized.equals(CatalogText.normalize(v.getSku()).replace(" ",
                    "")));
                int rank = exact ? 0 : CatalogText.score(q, searchable);
                if (!exact && rank >= 0)
                    rank++;
                eligible = eligible && rank >= 0;
                ranks.put(p.getId(), rank);
            }
            Map<String, Set<String>> options = new LinkedHashMap<>(attributes.getOrDefault(p.getId(), Map.of()));
            addFacetValue(options, "brands", Objects.toString(p.getBrandId(), ""));
            addFacetValue(options, "instrument_type", p.getInstrumentType());
            addFacetValue(options, "material", p.getMaterial());
            addFacetValue(options, "origin", p.getOrigin());
            active.forEach(v -> addFacetValue(options, "color", v.getColor()));
            rows.add(new CatalogFacetFilter.Row(p.getId(), p.getCategoryId().toString(), (BigDecimal) item.get("price"),
                eligible, options));
        }
        var evaluated = CatalogFacetFilter.evaluate(rows, selection);
        Comparator<Long> order;
        if ("asc".equals(sort) || "desc".equals(sort)) {
            order = Comparator.comparing(id -> (BigDecimal) summaries.get(id).get("price"));
            if ("desc".equals(sort))
                order = order.reversed();
        } else
            order = Comparator.comparingInt(id -> ranks.getOrDefault(id, 0));
        var sorted = evaluated.ids().stream().sorted(order.thenComparing(Comparator.reverseOrder())).toList();
        int start = (int) Math.min((long) page * size, sorted.size());
        var result = new PageImpl<>(sorted.subList(start, Math.min(start + size, sorted.size())).stream().map(summaries::get)
            .toList(), PageRequest.of(page, size), sorted.size());
        Map<String, Object> facets = new LinkedHashMap<>();
        List<Map<String, Object>> attrRows = new ArrayList<>();
        evaluated.counts().forEach((key, counts) -> {
            if (key.startsWith("attr:"))
                counts.forEach((value, count) -> attrRows.add(Map.of("attributeId", Long.parseLong(key.substring(5)),
                    "name", attributeNames.getOrDefault(key, "Thuộc tính #" + key.substring(5)), "value", value,
                    "count", count)));
            else
                facets.put(key, counts.entrySet().stream().map(e -> Map.of("value", e.getKey(), "count", e.getValue()))
                    .toList());
        });
        attrRows.sort(Comparator.comparing((Map<String, Object> r) -> r.get("name").toString()).thenComparing(r -> r.get("value")
            .toString()));
        facets.put("attributes", attrRows);
        return Map.of("result", result, "facets", facets);
    }

    private static void addFacetValue(Map<String, Set<String>> map, String key, String value) {
        if (value != null && !value.isBlank())
            map.computeIfAbsent(key, k -> new LinkedHashSet<>()).add(value);
    }

    public Map<String, Object> facets(Long category) {
        String scope = " FROM products p JOIN categories c ON c.id=p.category_id AND c.is_active=1 LEFT JOIN brands b ON b.id=p.brand_id ";
        String visible = " WHERE p.is_active=1 AND (p.brand_id IS NULL OR b.is_active=1) AND (? IS NULL OR p.category_id=?) ";
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("categories", db.queryForList("SELECT p.category_id AS value,COUNT(*) AS count" + scope + " WHERE p.is_active=1 AND (p.brand_id IS NULL OR b.is_active=1) GROUP BY p.category_id"));
        out.put("brands", db.queryForList("SELECT p.brand_id AS value,COUNT(*) AS count" + scope + visible
            + " AND p.brand_id IS NOT NULL GROUP BY p.brand_id", category, category));
        for (String key : List.of("material", "origin", "instrument_type"))
            out.put(key, db.queryForList("SELECT p." + key + " AS value,COUNT(*) AS count" + scope + visible
                + " AND p." + key + " IS NOT NULL AND TRIM(p." + key + ")<>'' GROUP BY p." + key + " ORDER BY p."
                + key, category, category));
        out.put("color", db.queryForList("SELECT v.color AS value,COUNT(DISTINCT p.id) AS count" + scope + " JOIN product_variants v ON v.product_id=p.id AND v.is_active=1"
            + visible + " AND v.color IS NOT NULL AND TRIM(v.color)<>'' GROUP BY v.color ORDER BY v.color",
            category, category));
        out.put("attributes", category == null ? List.of() : db.queryForList("SELECT a.id AS attributeId,a.name,av.attribute_value AS value,COUNT(DISTINCT p.id) AS count"
            + scope + " JOIN product_attribute_values av ON av.product_id=p.id JOIN product_attributes a ON a.id=av.attribute_id"
            + visible + " GROUP BY a.id,a.name,av.attribute_value ORDER BY a.name,av.attribute_value", category,
            category));
        return out;
    }

    public List<Map<String, Object>> popularSearches() {
        // Never publish raw customer queries. Use only names of visible products matched to opt-in SEARCH events.
        return db.queryForList("SELECT p.id,p.name,COUNT(*) AS searches FROM user_behavior_events e JOIN products p ON p.id=e.product_id JOIN categories c ON c.id=p.category_id AND c.is_active=1 LEFT JOIN brands b ON b.id=p.brand_id WHERE e.event_type='SEARCH' AND e.created_at>=DATE_SUB(NOW(),INTERVAL 30 DAY) AND p.is_active=1 AND (p.brand_id IS NULL OR b.is_active=1) GROUP BY p.id,p.name HAVING COUNT(DISTINCT COALESCE(CONCAT('U:',e.user_id),CONCAT('V:',e.visitor_hash)))>=3 ORDER BY searches DESC,p.id LIMIT 6");
    }

    public Object detail(Long id) {
        Product p = products.findById(id).filter(this::isVisible).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy nhạc cụ"));
        var active = variants.findByProductId(id).stream().filter(v -> Boolean.TRUE.equals(v.getIsActive())).toList();
        var promo = p.getPromotionId() == null ? null : promotions.findById(p.getPromotionId()).orElse(null);
        LocalDateTime now = LocalDateTime.now();
        Map<String, Object> map = summary(p, active, promo, now);
        map.put("brandName", p.getBrandId() == null ? null : brands.findById(p.getBrandId()).map(Brand::getName).orElse(null));
        map.put("categoryName", categories.findById(p.getCategoryId()).map(Category::getName).orElse(null));
        map.put("warrantyMonths", p.getWarrantyMonths());
        map.put("variants", active.stream().map(v -> {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("id", v.getId());
            entry.put("name", v.getVariantName());
            entry.put("sku", v.getSku());
            entry.put("color", v.getColor());
            entry.put("price", effectivePrice(v, promo, now));
            entry.put("originalPrice", v.getPrice());
            entry.put("stock", v.getStockQuantity());
            return entry;
        }).toList());
        map.put("images", images.findByProductIdOrderBySortOrderAscIdAsc(id).stream().map(ProductImage::getImageUrl).toList());
        var attributeValues = values.findByProductId(id);
        Map<Long, ProductAttribute> byId = new HashMap<>();
        attrs.findAllById(attributeValues.stream().map(ProductAttributeValue::getAttributeId).toList()).forEach(a -> byId.put(a.getId(),
            a));
        map.put("attributes", attributeValues.stream().map(v -> {
            var a = byId.get(v.getAttributeId());
            return Map.of("name", a == null ? "" : a.getName(), "value", v.getAttributeValue());
        }).toList());
        var rating = db.queryForMap("SELECT COUNT(*) ratingCount,COALESCE(AVG(rating),0) ratingAverage FROM reviews WHERE product_id=? AND is_visible=1",
            id);
        map.put("ratingCount", rating.get("ratingCount"));
        map.put("ratingAverage", rating.get("ratingAverage"));
        return map;
    }
}
