package vn.edu.iuh.musicstore.controller;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.model.ProductAttributeValue;
import vn.edu.iuh.musicstore.repository.ProductAttributeValueRepository;
import java.util.*;

@RestController
@RequestMapping("/api/admin/attribute-values")
public class ProductAttributeValueController {
    @org.springframework.beans.factory.annotation.Autowired
    private vn.edu.iuh.musicstore.service.AuditLog audit;
    private final ProductAttributeValueRepository repo;
    public ProductAttributeValueController(ProductAttributeValueRepository repo) {
        this.repo = repo;
    }

    @org.springframework.beans.factory.annotation.Autowired
    private vn.edu.iuh.musicstore.repository.ProductRepository products;

    @org.springframework.beans.factory.annotation.Autowired
    private vn.edu.iuh.musicstore.repository.ProductAttributeRepository attributes;

    @GetMapping
    public Object list() {
        return repo.findAll();
    }

    @PostMapping
    @Transactional
    public Object add(@RequestBody Map<String, Object> body) {
        var v = new ProductAttributeValue();
        try {
            v.setProductId(Long.parseLong(Objects.toString(body.get("productId"), "")));
            v.setAttributeId(Long.parseLong(Objects.toString(body.get("attributeId"), "")));
        } catch (NumberFormatException ex) {
            throw vn.edu.iuh.musicstore.service.ErrorUtil.bad("Chọn sản phẩm và thuộc tính hợp lệ");
        }
        String value = Objects.toString(body.get("attributeValue"), "").trim();
        if (!products.existsById(v.getProductId()) || !attributes.existsById(v.getAttributeId()) || value.isBlank()
            || value.length() > 250)
            throw vn.edu.iuh.musicstore.service.ErrorUtil.bad("Sản phẩm, thuộc tính hoặc giá trị không hợp lệ");
        v.setAttributeValue(value);
        var key = new ProductAttributeValue.ProductAttributeValueId();
        key.productId = v.getProductId();
        key.attributeId = v.getAttributeId();
        var before = repo.findById(key).map(x -> Map. < String, Object > of("attributeId", x.getAttributeId(),
            "attributeValue", x.getAttributeValue())).orElse(Map.of());
        var saved = repo.save(v);
        audit.record("ATTRIBUTE_SAVE", "attribute-values", v.getProductId(), before, Map.of("attributeId",
            v.getAttributeId(), "attributeValue", value));
        return saved;
    }

    @DeleteMapping
    @Transactional
    public void delete(@RequestParam Long productId, @RequestParam Long attributeId) {
        var id = new ProductAttributeValue.ProductAttributeValueId();
        id.productId = productId;
        id.attributeId = attributeId;
        var old = repo.findById(id);
        if (old.isPresent()) {
            repo.deleteById(id);
            audit.record("ATTRIBUTE_REMOVE", "attribute-values", productId, Map.of("attributeId", attributeId,
                "attributeValue", old.get().getAttributeValue()), Map.of("linked", false));
        }
    }
}
