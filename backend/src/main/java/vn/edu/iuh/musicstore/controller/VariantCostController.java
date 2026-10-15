package vn.edu.iuh.musicstore.controller;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.repository.ProductVariantRepository;
import vn.edu.iuh.musicstore.service.AuditLog;
import vn.edu.iuh.musicstore.service.ErrorUtil;
import java.math.BigDecimal;
import java.util.*;

@RestController
@RequestMapping("/api/admin/variant-cost")
public class VariantCostController {
    @org.springframework.beans.factory.annotation.Autowired
    private AuditLog audit;
    private final ProductVariantRepository repo;
    public VariantCostController(ProductVariantRepository repo) {
        this.repo = repo;
    }

    @GetMapping("/{id}")
    public Object get(@PathVariable Long id) {
        var v = repo.findById(id).orElseThrow(() -> ErrorUtil.notFound("Không thấy biến thể"));
        var m = new HashMap<String, Object>();
        m.put("unitCost", v.getUnitCost());
        return m;
    }

    @PutMapping("/{id}")
    @Transactional
    public Object put(@PathVariable Long id, @RequestBody Map<String, BigDecimal> form) {
        var cost = form.get("unitCost");
        if (cost == null || cost.signum() < 0 || cost.compareTo(new BigDecimal("9999999999999.99")) > 0)
            throw ErrorUtil.bad("Giá vốn không hợp lệ");
        var v = repo.lockById(id).orElseThrow(() -> ErrorUtil.notFound("Không thấy biến thể"));
        var before = audit.snapshot(v);
        v.setUnitCost(cost);
        repo.save(v);
        audit.record("UPDATE", "variant-cost", id, before, audit.snapshot(v));
        return Map.of("unitCost", cost);
    }
}
