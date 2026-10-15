package vn.edu.iuh.musicstore.controller;

import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.service.OrderService;
import vn.edu.iuh.musicstore.service.ComplaintCaseService;
import vn.edu.iuh.musicstore.service.BehaviorTrackingService;
import vn.edu.iuh.musicstore.repository.ProductVariantRepository;
import vn.edu.iuh.musicstore.model.OrderItem;
import vn.edu.iuh.musicstore.dto.CheckoutRequest;
import java.util.*;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService svc;
    private final BehaviorTrackingService behavior;
    private final ProductVariantRepository variants;
    private final ComplaintCaseService cases;
    public OrderController(OrderService svc, BehaviorTrackingService behavior,
        ProductVariantRepository variants, ComplaintCaseService cases) {
        this.svc = svc;
        this.behavior = behavior;
        this.variants = variants;
        this.cases = cases;
    }

    @PostMapping("/checkout")
    public Object checkout(@RequestBody CheckoutRequest req,
    @RequestHeader(value = "X-Guest-Token", required = false) String guest,
    @RequestHeader(value = "X-Analytics-Consent", required = false) String consent) {
        Object result = svc.checkout(req, true);
        // existing transactional checkout
        if (result instanceof Map<?, ?> response && !Boolean.TRUE.equals(response.get("replayed")) && response.get("items") instanceof List<?> items) {
            for (Object entry : items) {
                if (entry instanceof OrderItem item) {
                    variants.findById(item.getVariantId()).ifPresent(v -> behavior.record("ORDER_PLACED", v.getProductId(),
                        item.getQuantity(), null, guest, consent));
                }
            }
        }
        return result;
    }

    public record ChangePaymentMethod(String method) {}

    @PostMapping("/{id}/payment/change-method")
    public Object changePayment(@PathVariable Long id, @RequestBody ChangePaymentMethod request) {
        return svc.changePaymentByCustomer(id, request.method());
    }

    @PostMapping("/{id}/payment/retry")
    public Object retryPayment(@PathVariable Long id) {
        return svc.retryPaymentByCustomer(id);
    }

    @PostMapping("/{id}/payment/demo-success")
    public Object simulatePay(@PathVariable Long id,
    @RequestHeader(value = "X-Guest-Token", required = false) String guest,
    @RequestHeader(value = "X-Analytics-Consent", required = false) String consent) {
        Object result = svc.payByCustomer(id);
        // The payment has ALREADY succeeded; track only when the customer opted in.
        if (result instanceof Map<?, ?> response && !Boolean.TRUE.equals(response.get("replayed")) && response.get("items") instanceof List<?> items) {
            for (Object entry : items) {
                if (entry instanceof OrderItem item) {
                    variants.findById(item.getVariantId()).ifPresent(v -> behavior.record("PAYMENT_COMPLETED",
                        v.getProductId(), item.getQuantity(), null, guest, consent));
                }
            }
        }
        return result;
    }

    @PostMapping("/{id}/payment/demo-failure")
    public Object simulateFail(@PathVariable Long id) {
        return svc.failPaymentByCustomer(id);
    }

    private List<Long> parseSelected(String value) {
        if (value == null || value.isBlank())
            return null;
        try {
            return Arrays.stream(value.split(",")).map(String::trim).map(Long::valueOf).toList();
        } catch (NumberFormatException e) {
            throw vn.edu.iuh.musicstore.service.ErrorUtil.bad("Danh sách sản phẩm chọn không hợp lệ");
        }
    }

    @GetMapping("/preview")
    public Object preview(@RequestParam(required = false) String coupon,
    @RequestParam(required = false) String cartItemIds, @RequestParam(required = false) String province) {
        return svc.preview(coupon, parseSelected(cartItemIds), province);
    }

    @GetMapping
    public Object mine() {
        return svc.mine();
    }

    @GetMapping("/cards")
    public Object cards(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size,
    @RequestParam(defaultValue = "") String status, @RequestParam(defaultValue = "") String q, @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate from,
    @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate to) {
        return svc.mineCards(page, size, status, q, from, to);
    }

    @GetMapping("/{id}")
    public Object detail(@PathVariable Long id) {
        return svc.mine(id);
    }

    public record CancelReason(String reason) {}

    @PostMapping("/{id}/cancel")
    public Object cancel(@PathVariable Long id, @RequestBody CancelReason body) {
        return svc.cancelMine(id, body == null ? null : body.reason());
    }

    @PostMapping("/{id}/confirm-received")
    public Object confirmReceived(@PathVariable Long id) {
        return svc.confirmReceived(id);
    }

    @PostMapping("/{id}/complaint")
    public Object complaint(@PathVariable Long id, @RequestBody CancelReason body) {
        throw vn.edu.iuh.musicstore.service.ErrorUtil.bad("Vui lòng chọn sản phẩm và số lượng trong mục Khiếu nại & bảo hành");
    }

    @PostMapping("/{id}/buy-again")
    public Object buyAgain(@PathVariable Long id) {
        return svc.buyAgain(id);
    }
}
