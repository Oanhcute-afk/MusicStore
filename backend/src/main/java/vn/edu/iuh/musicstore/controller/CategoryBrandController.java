package vn.edu.iuh.musicstore.controller;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.model.CategoryBrand;
import vn.edu.iuh.musicstore.repository.CategoryBrandRepository;
import java.util.*;

@RestController
@RequestMapping("/api/admin/category-brands")
public class CategoryBrandController {
    @org.springframework.beans.factory.annotation.Autowired
    private vn.edu.iuh.musicstore.service.AuditLog audit;
    private final CategoryBrandRepository repo;
    public CategoryBrandController(CategoryBrandRepository repo) {
        this.repo = repo;
    }

    @org.springframework.beans.factory.annotation.Autowired
    private vn.edu.iuh.musicstore.repository.CategoryRepository categories;

    @org.springframework.beans.factory.annotation.Autowired
    private vn.edu.iuh.musicstore.repository.BrandRepository brands;

    @GetMapping
    public Object all() {
        return repo.findAll();
    }

    @PostMapping
    @Transactional
    public Object add(@RequestBody Map<String, Long> body) {
        if (body.get("categoryId") == null || body.get("brandId") == null || !categories.existsById(body.get("categoryId"))
            || !brands.existsById(body.get("brandId")))
            throw vn.edu.iuh.musicstore.service.ErrorUtil.bad("Danh mục hoặc thương hiệu không tồn tại");
        CategoryBrand b = new CategoryBrand();
        b.setCategoryId(body.get("categoryId"));
        b.setBrandId(body.get("brandId"));
        var key = new CategoryBrand.CategoryBrandId();
        key.categoryId = b.getCategoryId();
        key.brandId = b.getBrandId();
        boolean existed = repo.existsById(key);
        var saved = repo.save(b);
        if (!existed)
            audit.record("LINK_BRAND", "category-brands", b.getCategoryId(), Map.of(), Map.of("categoryId",
                b.getCategoryId(), "brandId", b.getBrandId()));
        return saved;
    }

    @DeleteMapping
    @Transactional
    public void delete(@RequestParam Long categoryId, @RequestParam Long brandId) {
        var id = new CategoryBrand.CategoryBrandId();
        id.categoryId = categoryId;
        id.brandId = brandId;
        if (repo.existsById(id)) {
            repo.deleteById(id);
            audit.record("UNLINK_BRAND", "category-brands", categoryId, Map.of("categoryId", categoryId, "brandId",
                brandId), Map.of("linked", false));
        }
    }
}
