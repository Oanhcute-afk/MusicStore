package vn.edu.iuh.musicstore.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.iuh.musicstore.model.ProductVariant;
import vn.edu.iuh.musicstore.repository.ProductVariantRepository;
import java.util.*;

@Service
public class InventoryLedger {
    @org.springframework.beans.factory.annotation.Autowired
    private AuditLog audit;
    private final JdbcTemplate db;
    private final ProductVariantRepository variants;
    private final CurrentUser current;
    public InventoryLedger(JdbcTemplate db, ProductVariantRepository variants, CurrentUser current) {
        this.db = db;
        this.variants = variants;
        this.current = current;
    }
    // Caller holds the variant row lock. JDBC insert participates in the same JPA transaction.
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    public void record(ProductVariant v, int before, int damagedDelta, String kind, Long ref, Long actor, String reason) {
        db.update("INSERT INTO inventory_movements(variant_id,available_before,available_after,damaged_delta,kind,reference_id,actor_id,reason) VALUES(?,?,?,?,?,?,?,?)",
            v.getId(), before, v.getStockQuantity(), damagedDelta, kind, ref, actor, reason);
    }

    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public void adjust(Long id, String kind, Integer quantity, String reason) {
        var actor = current.get();
        if (!"ADMIN".equals(actor.getRole()))
            throw ErrorUtil.forbidden();
        if (quantity == null || quantity < 1 || quantity > 100000 || reason == null || reason.strip().length() < 5
            || reason.strip().length() > 500)
            throw ErrorUtil.bad("Số lượng 1–100.000; lý do 5–500 ký tự");
        var v = variants.lockById(id).orElseThrow(() -> ErrorUtil.notFound("Không thấy biến thể"));
        int before = v.getStockQuantity();
        long damaged = db.queryForObject("SELECT COALESCE(SUM(damaged_delta),0) FROM inventory_movements WHERE variant_id=?",
            Long.class, id);
        int delta = 0, damage = 0;
        switch (Objects.toString(kind, "")) {
            case "ADJUST_IN" -> delta = quantity;
            case "ADJUST_OUT" -> delta = -quantity;
            case "QUARANTINE" -> {
                delta = -quantity;
                damage = quantity;
            }
            case "RECOVER" -> {
                delta = quantity;
                damage = -quantity;
            }
            case "DISPOSE" -> damage = -quantity;
            case "DAMAGED_OPENING" -> damage = quantity;
            default -> throw ErrorUtil.bad("Loại điều chỉnh không hợp lệ");
        }
        long after = (long) before + delta;
        if (after < 0 || after > Integer.MAX_VALUE || damaged + damage < 0)
            throw ErrorUtil.bad("Không đủ tồn khả dụng hoặc hàng cách ly");
        v.setStockQuantity((int) after);
        variants.save(v);
        record(v, before, damage, kind, null, actor.getId(), reason.strip());
        audit.record("ADJUST", "inventory", v.getId(), java.util.Map.of("stockQuantity", before), java.util.Map.of("stockQuantity",
            v.getStockQuantity(), "reason", reason.strip(), "kind", kind));
    }

    private static final String STOCK = """
        SELECT v.id AS variantId,v.sku,p.name AS productName,v.variant_name AS variantName,v.is_active AS active,
          v.stock_quantity AS available,CASE WHEN v.is_active=1 AND p.is_active=1 AND c.is_active=1 AND (p.brand_id IS NULL OR b.is_active=1) THEN v.stock_quantity ELSE 0 END AS sellableAvailable,COALESCE(a.held,0) AS held,COALESCE(a.allocated,0) AS allocated,
          COALESCE(d.damaged,0) AS damaged
        FROM product_variants v JOIN products p ON p.id=v.product_id JOIN categories c ON c.id=p.category_id LEFT JOIN brands b ON b.id=p.brand_id
        LEFT JOIN (SELECT i.variant_id,
            SUM(CASE WHEN o.payment_method<>'COD' AND NOT EXISTS(SELECT 1 FROM payments pm WHERE pm.order_id=o.id AND pm.status='PAID') THEN i.quantity ELSE 0 END) held,
            SUM(CASE WHEN o.payment_method='COD' OR EXISTS(SELECT 1 FROM payments pm WHERE pm.order_id=o.id AND pm.status='PAID') THEN i.quantity ELSE 0 END) allocated
          FROM order_items i JOIN orders o ON o.id=i.order_id
          WHERE o.inventory_deducted=1 AND o.status IN ('PENDING','INFO_INVALID','CONFIRMED','PREPARING','READY_TO_SHIP','CANCEL_REQUESTED')
          AND NOT EXISTS(SELECT 1 FROM shipments s WHERE s.order_id=o.id AND s.status IN ('SHIPPING','DELIVERED','FAILED','WAITING_REDELIVERY'))
          GROUP BY i.variant_id) a ON a.variant_id=v.id
        LEFT JOIN (SELECT variant_id,SUM(damaged_delta) damaged FROM inventory_movements GROUP BY variant_id) d ON d.variant_id=v.id
        """;

    @Transactional(readOnly = true)
    public Object overview(String q, int page, int size) {
        size = Math.min(100, Math.max(1, size));
        page = Math.max(0, page);
        String term = "%" + Objects.toString(q, "").strip() + "%";
        String filter = " WHERE (v.sku LIKE ? OR p.name LIKE ?)";
        var totals = db.queryForMap("SELECT COALESCE(SUM(available),0) available,COALESCE(SUM(sellableAvailable),0) sellableAvailable,COALESCE(SUM(held),0) held,COALESCE(SUM(allocated),0) allocated,COALESCE(SUM(damaged),0) damaged,COUNT(*) total FROM ("
            + STOCK + filter + ") x", term, term);
        return Map.of("totals", totals, "items", db.queryForList(STOCK + filter + " ORDER BY p.name,v.id LIMIT ? OFFSET ?",
            term, term, size, (long) page * size));
    }

    @Transactional(readOnly = true)
    public Object history(Long id, int page, int size) {
        size = Math.min(100, Math.max(1, size));
        page = Math.max(0, page);
        var totals = db.queryForMap("SELECT COUNT(*) total,COALESCE(SUM(available_after-available_before),0) net FROM inventory_movements WHERE variant_id=?",
            id);
        var items = db.queryForList("SELECT m.*,u.full_name actor_name FROM inventory_movements m LEFT JOIN users u ON u.id=m.actor_id WHERE m.variant_id=? ORDER BY m.id DESC LIMIT ? OFFSET ?",
            id, size, (long) page * size);
        var opening = db.queryForList("SELECT available_before FROM inventory_movements WHERE variant_id=? ORDER BY id LIMIT 1",
            id);
        return Map.of("totals", totals, "items", items, "opening", opening.isEmpty() ? 0 : opening.get(0).get("available_before"));
    }
}
