package vn.edu.iuh.musicstore.controller;

import java.math.BigDecimal;
import java.util.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.model.Product;
import vn.edu.iuh.musicstore.model.Wishlist;
import vn.edu.iuh.musicstore.repository.ProductRepository;
import vn.edu.iuh.musicstore.repository.WishlistRepository;
import vn.edu.iuh.musicstore.service.CatalogService;
import vn.edu.iuh.musicstore.service.CurrentUser;
import vn.edu.iuh.musicstore.service.ErrorUtil;

@RestController
@RequestMapping("/api/wishlist")
public class WishlistController {
    private final WishlistRepository repo;
    private final ProductRepository products;
    private final CatalogService catalog;
    private final CurrentUser current;

    public WishlistController(WishlistRepository repo, ProductRepository products, CatalogService catalog,
        CurrentUser current) {
        this.repo = repo;
        this.products = products;
        this.catalog = catalog;
        this.current = current;
    }

    private Long customerId() {
        var user = current.get();
        if (!"CUSTOMER".equals(user.getRole())) {
            throw ErrorUtil.forbidden();
        }
        return user.getId();
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<Map<String, Object>> list() {
        Long uid = customerId();
        List<Wishlist> saved = repo.findByUserIdOrderByCreatedAtDescProductIdDesc(uid);
        Map<Long, Product> byId = new HashMap<>();
        products.findAllById(saved.stream().map(Wishlist::getProductId).toList())
            .forEach(p -> byId.put(p.getId(), p));
        List<Map<String, Object>> result = new ArrayList<>();
        for (Wishlist wish : saved) {
            Product p = byId.get(wish.getProductId());
            if (p == null || !catalog.isVisible(p)) continue;
            Map<String, Object> row = new LinkedHashMap<>(catalog.summary(p));
            row.put("savedAt", wish.getCreatedAt());
            row.put("savedPrice", wish.getSavedPrice());
            result.add(row);
        }
        return result;
    }

    @PostMapping("/{id}")
    @Transactional
    public Object add(@PathVariable Long id) {
        Long uid = customerId();
        Product product = products.findById(id).filter(catalog::isVisible)
            .orElseThrow(() -> ErrorUtil.notFound("Sản phẩm không tồn tại"));
        BigDecimal price = (BigDecimal) catalog.summary(product).get("price");
        repo.insertIfAbsent(uid, id, price);
        return Map.of("message", "Đã lưu yêu thích");
    }

    @DeleteMapping("/{id}")
    @Transactional
    public void remove(@PathVariable Long id) {
        repo.deleteOwned(customerId(), List.of(id));
    }

    public record BulkRemoval(List<Long> productIds) {}

    @PostMapping("/bulk-remove")
    @Transactional
    public Map<String, Integer> removeMany(@RequestBody BulkRemoval body) {
        Long uid = customerId();
        if (body == null || body.productIds() == null || body.productIds().isEmpty()
            || body.productIds().size() > 100 || body.productIds().stream().anyMatch(id -> id == null || id <= 0)) {
            throw ErrorUtil.bad("Chọn từ 1 đến 100 sản phẩm hợp lệ.");
        }
        return Map.of("removed", repo.deleteOwned(uid, new LinkedHashSet<>(body.productIds())));
    }
}
