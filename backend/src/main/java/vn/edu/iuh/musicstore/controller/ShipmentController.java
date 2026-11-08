package vn.edu.iuh.musicstore.controller;

import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.service.ShipmentService;
import java.util.Map;

@RestController
@RequestMapping("/api/staff/shipments")
public class ShipmentController {
    private final ShipmentService s;
    public ShipmentController(ShipmentService s) {
        this.s = s;
    }

    @GetMapping
    public Object all() {
        return s.all();
    }

    @GetMapping("/{id}")
    public Object detail(@PathVariable Long id) {
        return s.detail(id);
    }

    @GetMapping("/staff-options")
    public Object staffOptions() {
        return s.staffOptions();
    }

    @PostMapping
    public Object create(@RequestBody ShipmentService.Create r) {
        return s.create(r);
    }

    @PostMapping("/{id}/cancel-waiting")
    public Object cancelWaiting(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return s.cancelWaiting(id, body.get("reason"));
    }

    public record Retry(java.time.LocalDateTime at, String reason, boolean cancel, boolean returned) {}

    @PostMapping("/{id}/retry")
    public Object retry(@PathVariable Long id, @RequestBody Retry r) {
        return s.schedule(id, r.at(), r.reason(), r.cancel(), r.returned());
    }

    @PutMapping("/{id}/delay")
    public Object delay(@PathVariable Long id, @RequestBody Map<String, String> request) {
        return s.delay(id, request.get("reason"));
    }

    @PutMapping("/{id}/status")
    public Object update(@PathVariable Long id, @RequestBody Map<String, String> p) {
        return s.status(id, p.get("status"), p.get("reason"));
    }
}
