package vn.edu.iuh.musicstore.controller;

import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.service.InventoryLedger;

@RestController
@RequestMapping("/api/admin/inventory")
public class InventoryController {
    private final InventoryLedger ledger;
    public InventoryController(InventoryLedger ledger) {
        this.ledger = ledger;
    }

    @GetMapping
    public Object overview(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "0") int page,
    @RequestParam(defaultValue = "20") int size) {
        return ledger.overview(q, page, size);
    }

    @GetMapping("/{id}/history")
    public Object history(@PathVariable Long id, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return ledger.history(id, page, size);
    }

    public record Adjustment(String kind, Integer quantity, String reason) {}

    @PostMapping("/{id}/adjust")
    public void adjust(@PathVariable Long id, @RequestBody Adjustment a) {
        ledger.adjust(id, a.kind(), a.quantity(), a.reason());
    }
}
