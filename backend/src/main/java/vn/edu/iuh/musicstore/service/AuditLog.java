package vn.edu.iuh.musicstore.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;

@Service
public class AuditLog {
    private final JdbcTemplate db;
    private final CurrentUser current;
    private final ObjectMapper mapper;
    public AuditLog(JdbcTemplate db, CurrentUser current, ObjectMapper mapper) {
        this.db = db;
        this.current = current;
        this.mapper = mapper;
    }

    private static final Set<String> FIELDS = Set.of("shippingGroup", "name", "sku", "skuCode", "price", "basePrice",
        "unitCost", "stockQuantity", "isActive", "role", "isVisible", "discountValue", "discountType", "startAt",
        "endAt", "status", "reorderMin", "categoryId", "brandId", "promotionId", "visible", "quantity", "reason",
        "decision", "refundAmount", "orderId", "trackingCode", "assignedStaffId", "failureReason", "nextRetryAt",
        "receiptCode", "orderCode");
    public Map<String, Object> snapshot(Object obj) {
        if (obj == null)
            return Map.of();
        var m = mapper.convertValue(obj, new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {});
        m.keySet().retainAll(FIELDS);
        return m;
    }

    public void record(String action, String target, Long id, Map<String, Object> before, Map<String, Object> after) {
        var u = current.get();
        try {
            db.update("INSERT INTO audit_logs(actor_id,actor_name,actor_role,action,target,target_id,before_json,after_json) VALUES(?,?,?,?,?,?,?,?)",
                u.getId(), u.getFullName(), u.getRole(), action, target, id, mapper.writeValueAsString(before),
                mapper.writeValueAsString(after));
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException("Không ghi được audit", e);
        }
    }
}
