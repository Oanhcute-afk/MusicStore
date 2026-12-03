package vn.edu.iuh.musicstore.service;

import org.springframework.data.domain.Sort;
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
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private AuditLog auditTrail;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private UserRepository users;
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

    private User requireLeader() {
        User u = current.get();
        if (!Set.of("ADMIN", "STAFF_LEADER").contains(u.getRole()))
            throw ErrorUtil.forbidden();
        return u;
    }

    public Object all() {
        requireLeader();
        return receipts.findAll(Sort.by(Sort.Direction.DESC, "id"));
    }

    public List<Map<String, Object>> variants(String query) {
        requireLeader();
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

    public Map<String, Object> detail(Long id) {
        requireLeader();
        StockReceipt receipt = receipts.findById(id).orElseThrow(() -> ErrorUtil.notFound("Phiếu không tồn tại"));
        List<StockReceiptItem> receiptItems = lines.findByReceiptId(id);
        Map<Long, ProductVariant> variantMap = new HashMap<>();
        Set<Long> productIds = new HashSet<>();
        for (StockReceiptItem item : receiptItems) {
            if (item.getVariantId() != null && !variantMap.containsKey(item.getVariantId())) {
                variants.findById(item.getVariantId()).ifPresent(v -> {
                    variantMap.put(v.getId(), v);
                    if (v.getProductId() != null) productIds.add(v.getProductId());
                });
            }
        }
        Map<Long, String> productNames = new HashMap<>();
        if (!productIds.isEmpty()) {
            for (Product p : products.findAllById(productIds)) {
                productNames.put(p.getId(), p.getName() == null ? "" : p.getName());
            }
        }

        int totalQuantity = 0;
        BigDecimal totalAmount = BigDecimal.ZERO;
        List<Map<String, Object>> enrichedItems = new ArrayList<>();
        for (StockReceiptItem item : receiptItems) {
            ProductVariant v = variantMap.get(item.getVariantId());
            int qty = item.getQuantity() == null ? 0 : item.getQuantity();
            BigDecimal cost = item.getUnitCost() == null ? BigDecimal.ZERO : item.getUnitCost();
            BigDecimal lineTotal = cost.multiply(BigDecimal.valueOf(qty));
            totalQuantity += qty;
            totalAmount = totalAmount.add(lineTotal);

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", item.getId());
            row.put("receiptId", item.getReceiptId());
            row.put("variantId", item.getVariantId());
            row.put("variantSku", v != null && v.getSku() != null ? v.getSku() : "");
            row.put("productId", v != null ? v.getProductId() : null);
            row.put("productName", v != null ? productNames.getOrDefault(v.getProductId(), "") : "");
            row.put("variantName", v != null && v.getVariantName() != null ? v.getVariantName() : "");
            row.put("color", v != null && v.getColor() != null ? v.getColor() : "");
            row.put("currentStock", v != null && v.getStockQuantity() != null ? v.getStockQuantity() : 0);
            row.put("quantity", qty);
            row.put("unitCost", cost);
            row.put("lineTotal", lineTotal);
            enrichedItems.add(row);
        }

        String createdByName = "";
        if (users != null && receipt.getCreatedBy() != null) {
            createdByName = users.findById(receipt.getCreatedBy())
                .map(u -> u.getFullName() != null && !u.getFullName().isBlank() ? u.getFullName() : u.getUsername())
                .orElse("");
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalLines", enrichedItems.size());
        summary.put("totalQuantity", totalQuantity);
        summary.put("totalAmount", totalAmount);
        summary.put("createdByName", createdByName);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("receipt", receipt);
        res.put("items", enrichedItems);
        res.put("summary", summary);
        return res;
    }

    private record ValidatedLine(ProductVariant variant, int quantity, BigDecimal unitCost) {}

    private List<ValidatedLine> resolveAndValidateLines(StockReceiptRequest f) {
        if (f == null || f.items() == null || f.items().isEmpty())
            throw ErrorUtil.bad("Phiếu nhập phải có sản phẩm");
        List<ValidatedLine> resolved = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (ReceiptLine l : f.items()) {
            if (l == null)
                throw ErrorUtil.bad("Dòng nhập kho không hợp lệ");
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
            resolved.add(new ValidatedLine(variant, l.quantity(), l.unitCost()));
        }
        return resolved;
    }

    @Transactional
    public Object create(StockReceiptRequest f) {
        User u = requireLeader();
        List<ValidatedLine> resolved = resolveAndValidateLines(f);
        StockReceipt r = new StockReceipt();
        r.setReceiptCode("NK-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase());
        r.setCreatedBy(u.getId());
        r.setStatus("DRAFT");
        r.setNote(f.note());
        r.setCreatedAt(LocalDateTime.now());
        receipts.save(r);
        for (ValidatedLine line : resolved) {
            StockReceiptItem i = new StockReceiptItem();
            i.setReceiptId(r.getId());
            i.setVariantId(line.variant().getId());
            i.setQuantity(line.quantity());
            i.setUnitCost(line.unitCost());
            lines.save(i);
        }
        if (auditTrail != null)
            auditTrail.record("CREATE", "stock_receipts", r.getId(), Map.of(), Map.of("status", "DRAFT", "receiptCode",
                r.getReceiptCode()));
        return detail(r.getId());
    }

    @Transactional
    public Object update(Long id, StockReceiptRequest f) {
        requireLeader();
        StockReceipt r = receipts.lockById(id).orElseThrow(() -> ErrorUtil.notFound("Phiếu không tồn tại"));
        if (!"DRAFT".equals(r.getStatus()))
            throw ErrorUtil.bad("Chỉ được sửa phiếu nhập ở trạng thái DRAFT");
        List<ValidatedLine> resolved = resolveAndValidateLines(f);

        List<StockReceiptItem> existing = lines.findByReceiptId(id);
        Map<String, Object> before = new LinkedHashMap<>();
        before.put("receiptCode", r.getReceiptCode());
        before.put("note", r.getNote() == null ? "" : r.getNote());
        before.put("itemCount", existing.size());

        lines.deleteAll(existing);
        lines.flush();

        for (ValidatedLine line : resolved) {
            StockReceiptItem i = new StockReceiptItem();
            i.setReceiptId(r.getId());
            i.setVariantId(line.variant().getId());
            i.setQuantity(line.quantity());
            i.setUnitCost(line.unitCost());
            lines.save(i);
        }
        r.setNote(f.note());
        receipts.save(r);

        if (auditTrail != null) {
            Map<String, Object> after = new LinkedHashMap<>();
            after.put("receiptCode", r.getReceiptCode());
            after.put("note", r.getNote() == null ? "" : r.getNote());
            after.put("itemCount", resolved.size());
            auditTrail.record("UPDATE", "stock_receipts", r.getId(), before, after);
        }
        return detail(r.getId());
    }

    @Transactional
    public Map<String, Object> delete(Long id) {
        requireLeader();
        StockReceipt r = receipts.lockById(id).orElseThrow(() -> ErrorUtil.notFound("Phiếu không tồn tại"));
        if (!"DRAFT".equals(r.getStatus()))
            throw ErrorUtil.bad("Chỉ được xóa phiếu nhập ở trạng thái DRAFT");
        List<StockReceiptItem> existing = lines.findByReceiptId(id);
        lines.deleteAll(existing);
        receipts.delete(r);
        if (auditTrail != null) {
            auditTrail.record("DELETE_OR_HIDE", "stock_receipts", id,
                Map.of("receiptCode", r.getReceiptCode(), "status", r.getStatus()),
                Map.of());
        }
        return Map.of("deleted", true, "id", id, "receiptCode", r.getReceiptCode());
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
        User u = requireLeader();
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
