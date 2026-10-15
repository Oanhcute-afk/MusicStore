package vn.edu.iuh.musicstore.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.ai.SemanticCatalogService;
import java.util.Map;

@RestController
public class SemanticController {
    @org.springframework.beans.factory.annotation.Autowired
    private vn.edu.iuh.musicstore.service.AuditLog audit;
    private final SemanticCatalogService semantic;
    public SemanticController(SemanticCatalogService semantic) {
        this.semantic = semantic;
    }

    @GetMapping("/api/semantic/status")
    public Map<String, Object> status() {
        return Map.of("enabled", semantic.enabled(),
            "message", semantic.enabled() ? "Redis Vector Store đã được cấu hình" : "Đang dùng tìm kiếm từ khóa");
    }

    @GetMapping("/api/semantic/search")
    public Map<String, Object> search(@RequestParam("q") String query,
    @RequestParam(defaultValue = "8") int limit) {
        return semantic.search(query, limit);
    }

    @PostMapping("/api/admin/ai/reindex")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> reindex() {
        var result = semantic.reindex();
        audit.record("AI_REINDEX", "ai", null, Map.of(), Map.of("status", "COMPLETED", "indexed", result.getOrDefault("indexed",
            0), "removed", result.getOrDefault("removed", 0), "pending", result.getOrDefault("pending", 0)));
        return result;
    }
}
