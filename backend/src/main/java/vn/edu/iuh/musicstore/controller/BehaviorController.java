package vn.edu.iuh.musicstore.controller;

import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.service.BehaviorTrackingService;
import vn.edu.iuh.musicstore.service.CatalogService;
import java.util.Map;

@RestController
@RequestMapping("/api/behavior")
public class BehaviorController {
    private final BehaviorTrackingService tracking;
    private final CatalogService catalog;
    public BehaviorController(BehaviorTrackingService tracking, CatalogService catalog) {
        this.tracking = tracking;
        this.catalog = catalog;
    }

    public record Query(String keyword) {}

    @PostMapping("/search")
    public Map<String, Object> search(@RequestBody Query body,
    @RequestHeader(value = "X-Guest-Token", required = false) String guest,
    @RequestHeader(value = "X-Analytics-Consent", required = false) String consent) {
        String q = body == null ? null : body.keyword();
        Long matchedProduct = null;
        // Fix logic: chỉ truy vấn catalog để ghép sản phẩm khi người dùng đã đồng ý theo dõi (X-Analytics-Consent=true), tránh tốn query và xử lý dữ liệu khi chưa có consent
        if ("true".equalsIgnoreCase(consent) && q != null && !q.isBlank() && q.length() <= 120) {
            var result = catalog.search(q, null, null, null, null, null, 0, 1).getContent();
            if (!result.isEmpty() && result.get(0).get("id") instanceof Number number)
                matchedProduct = number.longValue();
        }
        tracking.record("SEARCH", matchedProduct, null, q, guest, consent);
        return Map.of("ok", true);
    }

    @GetMapping("/me")
    public Map<String, Object> profile(@RequestHeader(value = "X-Guest-Token", required = false) String guest) {
        return tracking.profile(guest);
    }

    @DeleteMapping("/me")
    public Map<String, Object> deleteMine(@RequestHeader(value = "X-Guest-Token", required = false) String guest) {
        return Map.of("deleted", tracking.deleteMine(guest));
    }
}
