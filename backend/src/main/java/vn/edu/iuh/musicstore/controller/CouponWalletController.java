package vn.edu.iuh.musicstore.controller;

import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.service.CouponWalletService;
import java.math.BigDecimal;
import java.util.Map;

@RestController
@RequestMapping("/api/coupons")
public class CouponWalletController {
    private final CouponWalletService service;
    public CouponWalletController(CouponWalletService service) {
        this.service = service;
    }

    @GetMapping("/available")
    public Object available() {
        return service.available();
    }

    @GetMapping("/mine")
    public Object mine() {
        return service.mine();
    }

    @PostMapping("/claim")
    public Object claim(@RequestBody Map<String, String> body) {
        return service.claim(body.get("code"));
    }

    @GetMapping("/checkout-options")
    public Object checkoutOptions(@RequestParam BigDecimal subtotal) {
        return service.checkoutOptions(subtotal);
    }

    @GetMapping("/best")
    public Object best(@RequestParam BigDecimal subtotal) {
        return service.best(subtotal);
    }
}
