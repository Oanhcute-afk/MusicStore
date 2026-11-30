package vn.edu.iuh.musicstore.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.iuh.musicstore.model.*;
import vn.edu.iuh.musicstore.dto.StockReceiptRequest;
import vn.edu.iuh.musicstore.dto.StockReceiptRequest.ReceiptLine;
import vn.edu.iuh.musicstore.repository.*;
import java.time.*;
import java.math.*;
import java.util.*;

@Service
public class StockService {
    @org.springframework.beans.factory.annotation.Autowired
    private AuditLog auditTrail;
    private final StockReceiptRepository receipts;
    private final StockReceiptItemRepository lines;
    private final ProductVariantRepository variants;
    private final ProductRepository products;
    private final CurrentUser current;
    private final InventoryLedger ledger;
    public StockService(StockReceiptRepository receipts, StockReceiptItemRepository lines, ProductVariantRepository variants,
        ProductRepository products, CurrentUser current, InventoryLedger ledger) {
        this.receipts = receipts;
        this.lines = lines;
        this.variants = variants;
        this.products = products;
        this.current = current;
        this.ledger = ledger;
    }

    public Object all() {
        return receipts.findAll();
    }

    public List<Map<String, Object>> variants(String query) {
        User u = current.get();
        if (!Set.of("ADMIN", "STAFF_LEADER").contains(u.getRole()))
            throw ErrorUtil.forbidden();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        Map<Long, String> productNames = new HashMap<>();
        for (Product p : products.findAll()) {
            productNames.put(p.getId(), p.getName() == null ? "" : p.getName());
        }
        return variants.findAll().stream()
            .filter(v -> {
                if (q.isEmpty()) return true;
                String sku = v.getSku() == null ? "" : v.getSku().toLowerCase(Locale.ROOT);
                String vName = v.getVariantName() == null ? "" : v.getVariantName().toLowerCase(Locale.ROOT);
                String pName = productNames.getOrDefault(v.getProductId(), "").toLowerCase(Locale.ROOT);
                return sku.contains(q) || vName.contains(q) || pName.contains(q);
            })
            .sorted(Comparator.comparing(
                v -> v.getSku() == null ? "" : v.getSku(),
                String.CASE_INSENSITIVE_ORDER))
            .map(v -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", v.getId());
                m.put("sku", v.getSku());
                m.put("productId", v.getProductId());
                m.put("productName", productNames.getOrDefault(v.getProductId(), ""));
                m.put("variantName", v.getVariantName() == null ? "" : v.getVariantName());
                m.put("color", v.getColor() == null ? "" : v.getColor());
                m.put("stockQuantity", v.getStockQuantity() == null ? 0 : v.getStockQuantity());
                m.put("unitCost", v.getUnitCost());
                m.put("isActive", v.getIsActive());
                return m;
            })
            .toList();
    }

    public Object detail(Long id) {
        return Map.of("receipt", receipts.findById(id).orElseThrow(() -> ErrorUtil.notFound("Phiếu không tồn tại")),
            "items", lines.findByReceiptId(id));
    }

    @Transactional
    public Object create(StockReceiptRequest f) {
        User u = current.get();
        if (!Set.of("ADMIN", "STAFF_LEADER").contains(u.getRole()))
            throw ErrorUtil.forbidden();
        if (f.items() == null || f.items().isEmpty())
            throw ErrorUtil.bad("Phiếu nhập phải có sản phẩm");
        StockReceipt r = new StockReceipt();
        r.setReceiptCode("NK-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase());
        r.setCreatedBy(u.getId());
        r.setStatus("DRAFT");
        r.setNote(f.note());
        r.setCreatedAt(LocalDateTime.now());
        receipts.save(r);
        Set<Long> seen = new HashSet<>();
        for (ReceiptLine l : f.items()) {
            ProductVariant variant;
            if (l.variantSku() != null && !l.variantSku().isBlank()) {
                String sku = l.variantSku().trim();
                variant = variants.findBySkuIgnoreCase(sku)
                    .orElseThrow(() -> ErrorUtil.bad("SKU biến thể không tồn tại: " + sku));
            } else if (l.variantId() != null) {
                variant = variants.findById(l.variantId())
                    .orElseThrow(() -> ErrorUtil.bad("Biến thể không tồn tại"));
            } else {
                throw ErrorUtil.bad("Vui lòng chọn SKU biến thể hợp lệ");
            }
            if (l.quantity() == null || l.quantity() <= 0 || l.unitCost() == null || l.unitCost().signum() < 0
                || !seen.add(variant.getId()))
                throw ErrorUtil.bad("Dòng nhập kho không hợp lệ hoặc trùng biến thể");
            StockReceiptItem i = new StockReceiptItem();
            i.setReceiptId(r.getId());
            i.setVariantId(variant.getId());
            i.setQuantity(l.quantity());
            i.setUnitCost(l.unitCost());
            lines.save(i);
        }
        if (auditTrail != null)
            auditTrail.record("CREATE", "stock_receipts", r.getId(), Map.of(), Map.of("status", "DRAFT", "receiptCode",
                r.getReceiptCode()));
        return detail(r.getId());
    }

    static BigDecimal calculateWeightedAverageUnitCost(
            int oldStock, BigDecimal oldUnitCost, int addedQuantity, BigDecimal importUnitCost) {
        if (importUnitCost == null || importUnitCost.signum() < 0)
            throw ErrorUtil.bad("Giá nhập không hợp lệ");
        if (oldStock <= 0 || oldUnitCost == null)
            return importUnitCost.setScale(0, RoundingMode.HALF_UP);
        BigDecimal totalValue = oldUnitCost.multiply(BigDecimal.valueOf(oldStock))
            .add(importUnitCost.multiply(BigDecimal.valueOf(addedQuantity)));
        BigDecimal totalQty = BigDecimal.valueOf(Math.addExact(oldStock, addedQuantity));
        return totalValue.divide(totalQty, 0, RoundingMode.HALF_UP);
    }

    @Transactional
    public Object complete(Long id) {
        User u = current.get();
        if (!Set.of("ADMIN", "STAFF_LEADER").contains(u.getRole()))
            throw ErrorUtil.forbidden();
        StockReceipt r = receipts.lockById(id).orElseThrow(() -> ErrorUtil.notFound("Phiếu không tồn tại"));
        if (!"DRAFT".equals(r.getStatus()))
            throw ErrorUtil.bad("Phiếu đã xử lý");
        for (StockReceiptItem item : lines.findByReceiptId(id).stream().sorted(Comparator.comparing(StockReceiptItem::getVariantId))
            .toList()) {
            var v = variants.lockById(item.getVariantId()).orElseThrow(() -> ErrorUtil.bad("Biến thể không tồn tại"));
            int before = v.getStockQuantity() == null ? 0 : v.getStockQuantity();
            BigDecimal newUnitCost = calculateWeightedAverageUnitCost(
                before, v.getUnitCost(), item.getQuantity(), item.getUnitCost());
            v.setUnitCost(newUnitCost);
            v.setStockQuantity(Math.addExact(before, item.getQuantity()));
            variants.save(v);
            ledger.record(v, before, 0, "RECEIPT", r.getId(), u.getId(), r.getReceiptCode());
        }
        r.setStatus("COMPLETED");
        r.setCompletedAt(LocalDateTime.now());
        receipts.save(r);
        if (auditTrail != null)
            auditTrail.record("STOCK_COMPLETE", "stock_receipts", id, Map.of("status", "DRAFT"), Map.of("status",
                "COMPLETED", "receiptCode", r.getReceiptCode()));
        return detail(id);
    }
}
