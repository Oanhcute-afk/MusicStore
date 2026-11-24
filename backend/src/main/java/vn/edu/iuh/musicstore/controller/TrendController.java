package vn.edu.iuh.musicstore.controller;

import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.service.TrendService;
import vn.edu.iuh.musicstore.service.BehaviorTrackingService;
import java.util.*;

@RestController
@RequestMapping("/api/trends")
public class TrendController {
    private final TrendService trends;
    private final BehaviorTrackingService behavior;
    public TrendController(TrendService trends, BehaviorTrackingService behavior) {
        this.trends = trends;
        this.behavior = behavior;
    }

    public record ProductViewRequest(String visitorId) {}

    @PostMapping("/products/{id}/view")
    public Map<String, Object> record(@PathVariable Long id, @RequestBody ProductViewRequest request,
    @RequestHeader(value = "X-Guest-Token", required = false) String guest,
    @RequestHeader(value = "X-Analytics-Consent", required = false) String consent) {
        Map<String, Object> result = trends.recordView(id, request == null ? null : request.visitorId());
        // Fix logic: chỉ ghi nhận sự kiện PRODUCT_VIEW khi lượt xem mới thực sự được lưu (recorded=true) để tránh F5 nhiều lần làm tăng ảo điểm quan tâm
        if (Boolean.TRUE.equals(result.get("recorded")))
            behavior.record("PRODUCT_VIEW", id, 1, null, guest, consent);
        return result;
    }

    @GetMapping("/products/{id}")
    public Map<String, Object> summary(@PathVariable Long id) {
        return trends.summary(id);
    }

    @GetMapping("/hot")
    public List<Map<String, Object>> hot(@RequestParam(defaultValue = "6") int limit) {
        return trends.hot(limit);
    }

    @GetMapping("/best-sellers")
    public List<Map<String, Object>> bestSellers(@RequestParam(defaultValue = "6") int limit) {
        return trends.bestSellers(limit);
    }
}
