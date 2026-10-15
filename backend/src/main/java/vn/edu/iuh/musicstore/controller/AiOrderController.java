package vn.edu.iuh.musicstore.controller;

import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.ai.AiOrderService;
import vn.edu.iuh.musicstore.service.BehaviorTrackingService;
import java.util.Map;

@RestController
@RequestMapping("/api/ai/orders")
public class AiOrderController {
    private final AiOrderService orders;
    private final BehaviorTrackingService behavior;
    public AiOrderController(AiOrderService orders, BehaviorTrackingService behavior) {
        this.orders = orders;
        this.behavior = behavior;
    }

    @PostMapping("/drafts")
    public Map<String, Object> preview(@RequestBody AiOrderService.DraftRequest request) {
        return orders.draft(request);
    }

    @PostMapping("/drafts/{token}/confirm")
    public Map<String, Object> confirm(@PathVariable String token,
    @RequestBody AiOrderService.ConfirmRequest request,
    @RequestHeader(value = "X-Guest-Token", required = false) String guestToken,
    @RequestHeader(value = "X-Analytics-Consent", required = false) String consent) {
        Map<String, Object> result = orders.confirm(token, request);
        if (Boolean.FALSE.equals(result.get("alreadyPlaced"))) {
            behavior.record("ORDER_PLACED", ((Number) result.get("productId")).longValue(),
            ((Number) result.get("quantity")).intValue(), null, guestToken, consent);
        }
        return result;
    }
}
