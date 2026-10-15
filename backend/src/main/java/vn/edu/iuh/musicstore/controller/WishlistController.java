package vn.edu.iuh.musicstore.controller;

import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.iuh.musicstore.model.*;
import vn.edu.iuh.musicstore.repository.*;
import vn.edu.iuh.musicstore.service.*;
import java.time.LocalDateTime;
import java.util.*;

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

    @GetMapping
    public Object list() {
        Long uid = current.get().getId();
        return repo.findAll().stream().filter(w -> uid.equals(w.getUserId())).map(w -> products.findById(w.getProductId())
            .filter(catalog::isVisible).map(catalog::summary).orElse(null)).filter(Objects::nonNull).toList();
    }

    @PostMapping("/{id}")
    @Transactional
    public Object add(@PathVariable Long id) {
        Long uid = current.get().getId();
        products.findById(id).filter(catalog::isVisible).orElseThrow(() -> ErrorUtil.notFound("Sản phẩm không tồn tại"));
        Wishlist.WishlistId key = new Wishlist.WishlistId();
        key.userId = uid;
        key.productId = id;
        if (!repo.existsById(key)) {
            Wishlist w = new Wishlist();
            w.setUserId(uid);
            w.setProductId(id);
            w.setCreatedAt(LocalDateTime.now());
            repo.save(w);
        }
        return Map.of("message", "Đã lưu yêu thích");
    }

    @DeleteMapping("/{id}")
    @Transactional
    public void remove(@PathVariable Long id) {
        Wishlist.WishlistId key = new Wishlist.WishlistId();
        key.userId = current.get().getId();
        key.productId = id;
        if (repo.existsById(key))
            repo.deleteById(key);
    }
}
