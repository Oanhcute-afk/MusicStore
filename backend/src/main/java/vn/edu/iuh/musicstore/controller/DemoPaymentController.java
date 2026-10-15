package vn.edu.iuh.musicstore.controller;

import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.service.OrderService;

@RestController
@RequestMapping("/api/admin/payments")
public class DemoPaymentController {
    private final OrderService svc;
    public DemoPaymentController(OrderService svc) {
        this.svc = svc;
    }
    // Chỉ admin có thể xác nhận thủ công trên môi trường thử nghiệm. KHÔNG phải callback thật từ VNPay/MoMo.
    @PostMapping("/{orderId}/refund-demo")
    public Object refund(@PathVariable Long orderId) {
        return svc.confirmRefundDemo(orderId);
    }

    @PostMapping("/{orderId}/confirm-demo")
    public Object confirm(@PathVariable Long orderId) {
        return svc.payDemo(orderId);
    }
}
