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
    private final CurrentUser current;
    private final InventoryLedger ledger;
    public StockService(StockReceiptRepository receipts, StockReceiptItemRepository lines, ProductVariantRepository variants,
        CurrentUser current, InventoryLedger ledger) {
        this.receipts = receipts;
        this.lines = lines;
        this.variants = variants;
        this.current = current;
        this.ledger = ledger;
    }

    public Object all() {
        return receipts.findAll();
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
            if (l.quantity() == null || l.quantity() <= 0 || l.unitCost() == null || l.unitCost().signum() < 0
                || !seen.add(l.variantId()))
                throw ErrorUtil.bad("Dòng nhập kho không hợp lệ hoặc trùng biến thể");
            variants.findById(l.variantId()).orElseThrow(() -> ErrorUtil.bad("Biến thể không tồn tại"));
            StockReceiptItem i = new StockReceiptItem();
            i.setReceiptId(r.getId());
            i.setVariantId(l.variantId());
            i.setQuantity(l.quantity());
            i.setUnitCost(l.unitCost());
            lines.save(i);
        }
        if (auditTrail != null)
            auditTrail.record("CREATE", "stock_receipts", r.getId(), Map.of(), Map.of("status", "DRAFT", "receiptCode",
                r.getReceiptCode()));
        return detail(r.getId());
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
            int before = v.getStockQuantity();
            v.setStockQuantity(Math.addExact(before, item.getQuantity()));
            v.setUnitCost(item.getUnitCost());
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
