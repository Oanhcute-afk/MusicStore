package vn.edu.iuh.musicstore.controller;

import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.service.StockService;
import vn.edu.iuh.musicstore.dto.StockReceiptRequest;

@RestController
@RequestMapping("/api/leader/stock")
public class StockController {
    private final StockService service;
    public StockController(StockService s) {
        service = s;
    }

    @GetMapping
    public Object all() {
        return service.all();
    }

    @GetMapping("/variants")
    public Object variants(@RequestParam(required = false) String q) {
        return service.variants(q);
    }

    @GetMapping("/{id}")
    public Object one(@PathVariable Long id) {
        return service.detail(id);
    }

    @PostMapping
    public Object create(@RequestBody StockReceiptRequest f) {
        return service.create(f);
    }

    @PostMapping("/{id}/complete")
    public Object complete(@PathVariable Long id) {
        return service.complete(id);
    }
}
