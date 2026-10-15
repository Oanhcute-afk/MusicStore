package vn.edu.iuh.musicstore.controller;

import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.repository.*;
import vn.edu.iuh.musicstore.service.CatalogService;
import java.math.BigDecimal;

@RestController
@RequestMapping("/api/catalog")
public class CatalogController {
    private final CatalogService catalog;
    private final CategoryRepository categories;
    private final BrandRepository brands;
    private final PromotionRepository promotions;
    public CatalogController(CatalogService catalog, CategoryRepository categories, BrandRepository brands,
        PromotionRepository promotions) {
        this.catalog = catalog;
        this.categories = categories;
        this.brands = brands;
        this.promotions = promotions;
    }

    @GetMapping("/categories")
    public Object categories() {
        return categories.findAll().stream().filter(c -> Boolean.TRUE.equals(c.getIsActive())).toList();
    }

    @GetMapping("/brands")
    public Object brands() {
        return brands.findAll().stream().filter(b -> Boolean.TRUE.equals(b.getIsActive())).toList();
    }

    @GetMapping("/promotions")
    public Object promotions() {
        return catalog.activePromotions();
    }

    @GetMapping("/filters")
    public Object filters() {
        return catalog.filterOptions();
    }

    @GetMapping("/facets")
    public Object facets(@RequestParam(required = false) Long categoryId) {
        return catalog.facets(categoryId);
    }

    @GetMapping("/popular-searches")
    public Object popularSearches() {
        return catalog.popularSearches();
    }

    @GetMapping("/browse")
    public Object browse(@RequestParam org.springframework.util.MultiValueMap<String, String> params) {
        return catalog.browse(params);
    }

    @GetMapping("/products")
    public Page<?> list(@RequestParam(required = false) String q, @RequestParam(required = false) Long categoryId,
    @RequestParam(required = false) Long brandId,
    @RequestParam(required = false) BigDecimal minPrice, @RequestParam(required = false) BigDecimal maxPrice,
    @RequestParam(required = false) Boolean featured,
    @RequestParam(required = false) String color, @RequestParam(required = false) String material, @RequestParam(required = false) String origin,
    @RequestParam(required = false) String priceRanges,
    @RequestParam(required = false) Long promotionId,
    @RequestParam(required = false) String sortPrice,
    @RequestParam(required = false) String instrumentType, @RequestParam(required = false) Long attributeId,
    @RequestParam(required = false) String attributeValue,
    @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "12") int size) {
        return catalog.search(q, categoryId, brandId, minPrice, maxPrice, featured,
            color, material, origin, priceRanges, promotionId, sortPrice, page, size, instrumentType, attributeId,
            attributeValue);
    }

    @org.springframework.beans.factory.annotation.Autowired
    private vn.edu.iuh.musicstore.ai.AiProductSearchService companionCatalog;

    @GetMapping("/products/{id}/companions")
    public Object companions(@PathVariable Long id, @RequestParam Long variantId) {
        catalog.detail(id);
        var rows = companionCatalog.bundleVariants();
        if (rows.stream().noneMatch(x -> ((Number) x.get("id")).longValue() == id && ((Number) x.get("variantId")).longValue() == variantId))
            return java.util.List.of();
        return vn.edu.iuh.musicstore.ai.AiBundlePlanner.companions(variantId, rows);
    }

    @GetMapping("/products/{id}")
    public Object detail(@PathVariable Long id) {
        return catalog.detail(id);
    }
}
