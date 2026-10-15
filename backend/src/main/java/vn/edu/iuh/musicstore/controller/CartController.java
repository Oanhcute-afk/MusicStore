package vn.edu.iuh.musicstore.controller;

import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.service.CartService;
import vn.edu.iuh.musicstore.service.BehaviorTrackingService;
import vn.edu.iuh.musicstore.repository.ProductVariantRepository;
import java.util.Map;

@RestController
@RequestMapping("/api/cart")
public class CartController {
    private final CartService cart;
    private final BehaviorTrackingService behavior;
    private final ProductVariantRepository variants;
    public CartController(CartService cart, BehaviorTrackingService behavior,
        ProductVariantRepository variants) {
        this.cart = cart;
        this.behavior = behavior;
        this.variants = variants;
    }

    @GetMapping
    public Object list(@RequestHeader(value = "X-Guest-Token", required = false) String guest) {
        return cart.list(guest);
    }

    @PostMapping
    public Object add(@RequestHeader(value = "X-Guest-Token", required = false) String guest,
    @RequestHeader(value = "X-Analytics-Consent", required = false) String consent,
    @RequestBody Map<String, Object> req) {
        long variantId = Long.parseLong(req.get("variantId").toString());
        int quantity = Integer.parseInt(req.getOrDefault("quantity", 1).toString());
        Object result = cart.add(guest, variantId, quantity);
        variants.findById(variantId).ifPresent(v -> behavior.record("ADD_TO_CART", v.getProductId(), quantity,
            null, guest, consent));
        return result;
    }

    public record BundleRequest(java.util.List<Long> variantIds, java.math.BigDecimal expectedTotal, String kind,
        java.math.BigDecimal max, boolean maxExclusive, java.math.BigDecimal min, boolean minExclusive, String brand) {}

    @PostMapping("/bundle")
    public Object bundle(@RequestHeader(value = "X-Guest-Token", required = false) String guest, @RequestBody BundleRequest request) {
        return cart.addBundleValidated(guest, request.variantIds(), request.expectedTotal(), request.kind(),
            new vn.edu.iuh.musicstore.ai.AiPriceConstraint(request.min(), request.minExclusive(), request.max(),
            request.maxExclusive()), request.brand());
    }

    public record CompanionRequest(Long mainVariantId, Long accessoryVariantId, java.math.BigDecimal expectedTotal) {}

    @PostMapping("/companions")
    public Object companions(@RequestHeader(value = "X-Guest-Token", required = false) String guest, @RequestBody CompanionRequest req) {
        return cart.addCompanions(guest, req.mainVariantId(), req.accessoryVariantId(), req.expectedTotal());
    }

    @PutMapping("/{id}")
    public Object update(@RequestHeader(value = "X-Guest-Token", required = false) String guest, @PathVariable Long id,
    @RequestBody Map<String,
        Integer> req) {
        return cart.quantity(guest, id, req.getOrDefault("quantity", 1));
    }

    @DeleteMapping("/{id}")
    public void delete(@RequestHeader(value = "X-Guest-Token", required = false) String guest, @PathVariable Long id) {
        cart.remove(guest, id);
    }

    @PostMapping("/merge")
    public Object merge(@RequestHeader("X-Guest-Token") String guest) {
        return cart.merge(guest);
    }
}
