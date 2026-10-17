package vn.edu.iuh.musicstore.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.iuh.musicstore.repository.*;
import vn.edu.iuh.musicstore.model.*;
import java.util.*;

@Service
public class CartService {
    @org.springframework.beans.factory.annotation.Autowired
    private vn.edu.iuh.musicstore.ai.AiProductSearchService bundleCatalog;
    private final CartItemRepository carts;
    private final ProductVariantRepository variants;
    private final ProductRepository products;
    private final CatalogService catalog;
    private final CurrentUser current;
    public CartService(CartItemRepository carts, ProductVariantRepository variants, ProductRepository products,
                       CatalogService catalog,
                       CurrentUser current) {
        this.carts = carts;
        this.variants = variants;
        this.products = products;
        this.catalog = catalog;
        this.current = current;
    }

    private String guest(String token) {
        if (token == null || !token.matches("[a-zA-Z0-9-]{20,100}"))
            throw ErrorUtil.bad("Thiếu X-Guest-Token hợp lệ");
        return token;
    }

    public List<CartItem> items(String token) {
        User user = current.optional();
        return user != null ? carts.findByUserId(user.getId()) : carts.findByGuestToken(guest(token));
    }

    public List<Map<String, Object>> list(String token) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (CartItem item : items(token)) {
            ProductVariant v = variants.findById(item.getVariantId()).orElse(null);
            if (v == null)
                continue;
            Product p = products.findById(v.getProductId()).orElse(null);
            if (p == null)
                continue;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", item.getId());
            m.put("variantId", v.getId());
            m.put("productId", p.getId());
            m.put("name", p.getName());
            m.put("variantName", v.getVariantName());
            m.put("image", p.getMainImageUrl());
            m.put("quantity", item.getQuantity());
            boolean available = catalog.isVisible(p) && Boolean.TRUE.equals(v.getIsActive());
            m.put("available", available);
            m.put("stock", available ? v.getStockQuantity() : 0);
            m.put("price", catalog.effectivePrice(p, v));
            m.put("originalPrice", v.getPrice());
            result.add(m);
        }
        return result;
    }

    @Transactional
    public Object add(String token, Long variantId, int qty) {
        if (qty < 1)
            throw ErrorUtil.bad("Số lượng phải lớn hơn 0");
        User user = current.optional();
        ProductVariant v = variants.lockById(variantId).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy biến thể"));
        Product p = products.findById(v.getProductId()).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy sản phẩm"));
        if (!catalog.isVisible(p) || !Boolean.TRUE.equals(v.getIsActive()))
            throw ErrorUtil.bad("Sản phẩm không còn kinh doanh");
        String t = user == null ? guest(token) : null;
        CartItem item = (user != null ? carts.lockByUserAndVariant(user.getId(), variantId) : carts.findByGuestTokenAndVariantId(t,
                variantId)).orElse(null);
        int newQty = qty + (item == null ? 0 : item.getQuantity());
        if (newQty > v.getStockQuantity())
            throw ErrorUtil.bad("Vượt quá số lượng tồn kho: " + v.getStockQuantity());
        if (item == null) {
            item = new CartItem();
            item.setUserId(user == null ? null : user.getId());
            item.setGuestToken(t);
            item.setVariantId(variantId);
        }
        item.setQuantity(newQty);
        carts.save(item);
        return list(token);
    }

    @Transactional
    public Object addCompanions(String token, Long main, Long accessory, java.math.BigDecimal total) {
        if (main == null || accessory == null || main <= 0 || accessory <= 0 || main.equals(accessory))
            throw ErrorUtil.bad("Chọn sản phẩm đi kèm hợp lệ");
        for (Long id : List.of(main, accessory).stream().sorted().toList())
            variants.lockById(id).orElseThrow(() -> ErrorUtil.notFound("Không thấy biến thể"));
        var rows = bundleCatalog.bundleVariants();
        var a = rows.stream().filter(x -> ((Number) x.get("variantId")).longValue() == main).findFirst().orElse(null);
        var c = rows.stream().filter(x -> ((Number) x.get("variantId")).longValue() == accessory).findFirst().orElse(null);
        if (a == null || c == null || !vn.edu.iuh.musicstore.ai.AiBundlePlanner.validSelection(vn.edu.iuh.musicstore.ai.AiBundlePlanner.companionKind(a),
                List.of(a, c), vn.edu.iuh.musicstore.ai.AiPriceConstraint.none(), ""))
            throw ErrorUtil.bad("Sản phẩm đi kèm không còn tương thích hoặc đủ hàng");
        return addBundle(token, List.of(main, accessory), total);
    }
    /** All or nothing: prices and stock are checked against locked variants before any cart mutation. */
    @Transactional
    public Object addBundleValidated(String token, List<Long> variantIds, java.math.BigDecimal expectedTotal,
                                     String kind, vn.edu.iuh.musicstore.ai.AiPriceConstraint budget, String brand) {
        if (kind == null || kind.isBlank())
            return addBundle(token, variantIds, expectedTotal);
        // legacy clients only
        if (variantIds == null || variantIds.size() < 2 || variantIds.size() > 3 || variantIds.stream().anyMatch(Objects::isNull)
                || budget.max() == null)
            throw ErrorUtil.bad("Bộ nhạc cụ không hợp lệ");
        for (Long id : variantIds.stream().distinct().sorted().toList())
            variants.lockById(id).orElseThrow(() -> ErrorUtil.notFound("Không thấy biến thể"));
        var rows = new java.util.HashMap<Long, Map<String, Object>>();
        for (var r : bundleCatalog.bundleVariants())
            rows.put(((Number) r.get("variantId")).longValue(), r);
        if (!vn.edu.iuh.musicstore.ai.AiBundlePlanner.validSelection(kind, variantIds.stream().map(rows::get).toList(),
                budget, brand))
            throw ErrorUtil.bad("Bộ không còn tương thích, đủ hàng hoặc đúng ngân sách. Vui lòng kiểm tra lại.");
        return addBundle(token, variantIds, expectedTotal);
    }

    @Transactional
    public Object addBundle(String token, List<Long> variantIds, java.math.BigDecimal expectedTotal) {
        if (variantIds == null || variantIds.size() < 2 || variantIds.size() > 3 || variantIds.stream().anyMatch(id -> id == null
                || id <= 0)
                || new HashSet<>(variantIds).size() != variantIds.size() || expectedTotal == null || expectedTotal.signum() < 0)
            throw ErrorUtil.bad("Bộ nhạc cụ không hợp lệ");
        List<Long> ordered = variantIds.stream().sorted().toList();
        java.math.BigDecimal total = java.math.BigDecimal.ZERO;
        Set<Long> productIds = new HashSet<>();
        for (Long id : ordered) {
            ProductVariant v = variants.lockById(id).orElseThrow(() -> ErrorUtil.notFound("Biến thể không tồn tại"));
            Product product = products.findById(v.getProductId()).orElseThrow(() -> ErrorUtil.notFound("Sản phẩm không tồn tại"));
            if (!productIds.add(product.getId()) || !catalog.isVisible(product) || !Boolean.TRUE.equals(v.getIsActive())
                    || v.getStockQuantity() == null || v.getStockQuantity() < 1)
                throw ErrorUtil.bad("Bộ nhạc cụ không còn đủ hàng");
            total = total.add(catalog.effectivePrice(product, v));
        }
        if (total.compareTo(expectedTotal) != 0)
            throw ErrorUtil.bad("Giá bộ nhạc cụ đã thay đổi. Vui lòng nhờ AI tư vấn lại.");
        for (Long id : ordered)
            add(token, id, 1);
        return list(token);
    }

    @Transactional
    public Object quantity(String token, Long id, int qty) {
        CartItem item = owned(id, token);
        if (qty <= 0) {
            carts.delete(item);
            return list(token);
        }
        ProductVariant v = variants.lockById(item.getVariantId()).orElseThrow(() -> ErrorUtil.notFound("Biến thể không tồn tại"));
        Product p = products.findById(v.getProductId()).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy sản phẩm"));
        if (!catalog.isVisible(p) || !Boolean.TRUE.equals(v.getIsActive()))
            throw ErrorUtil.bad("Sản phẩm không còn kinh doanh; bạn có thể xóa khỏi giỏ hàng");
        if (qty > v.getStockQuantity())
            throw ErrorUtil.bad("Vượt quá tồn kho");
        item.setQuantity(qty);
        carts.save(item);
        return list(token);
    }

    @Transactional
    public void remove(String token, Long id) {
        carts.delete(owned(id, token));
    }

    private CartItem owned(Long id, String token) {
        CartItem item = carts.findById(id).orElseThrow(() -> ErrorUtil.notFound("Không thấy sản phẩm trong giỏ"));
        User user = current.optional();
        if (user != null && !user.getId().equals(item.getUserId()) || user == null && !guest(token).equals(item.getGuestToken()))
            throw ErrorUtil.forbidden();
        return item;
    }

    @Transactional
    public Object merge(String token) {
        User user = current.get();
        String t = guest(token);
        for (CartItem item : carts.findByGuestToken(t)) {
            var exists = carts.findByUserIdAndVariantId(user.getId(), item.getVariantId());
            var variant = variants.findById(item.getVariantId()).orElse(null);
            if (variant == null) {
                carts.delete(item);
                continue;
            }
            if (exists.isPresent()) {
                CartItem owned = exists.get();
                owned.setQuantity(Math.min(variant.getStockQuantity(), owned.getQuantity() + item.getQuantity()));
                if (owned.getQuantity() > 0)
                    carts.save(owned);
                else
                    carts.delete(owned);
                carts.delete(item);
            } else {
                item.setUserId(user.getId());
                item.setGuestToken(null);
                item.setQuantity(Math.min(variant.getStockQuantity(), item.getQuantity()));
                if (item.getQuantity() > 0)
                    carts.save(item);
                else
                    carts.delete(item);
            }
        }
        return list(token);
    }
}
