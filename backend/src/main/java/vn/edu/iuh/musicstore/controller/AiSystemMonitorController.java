package vn.edu.iuh.musicstore.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.ai.AiSystemMonitorService;
import vn.edu.iuh.musicstore.ai.SemanticCatalogService;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/ai/monitor")
@PreAuthorize("hasRole('ADMIN')")
public class AiSystemMonitorController {
    @org.springframework.beans.factory.annotation.Autowired
    private vn.edu.iuh.musicstore.service.AuditLog audit;
    private final AiSystemMonitorService monitor;
    private final SemanticCatalogService semantic;
    private final vn.edu.iuh.musicstore.ai.AiRequestMetrics metrics;
    public AiSystemMonitorController(AiSystemMonitorService monitor, SemanticCatalogService semantic, vn.edu.iuh.musicstore.ai.AiRequestMetrics metrics) {
        this.monitor = monitor;
        this.semantic = semantic;
        this.metrics = metrics;
    }

    @GetMapping
    public Map<String, Object> status() {
        return monitor.status();
    }

    @GetMapping("/performance")
    public Map<String, Object> performance() {
        return metrics.summary();
    }

    @PostMapping("/probe")
    public ResponseEntity<Map<String, Object>> probe() {
        monitor.requestProbe();
        return accepted("Đã gửi yêu cầu kiểm tra kết nối");
    }

    @PostMapping("/sync")
    public ResponseEntity<Map<String, Object>> sync() {
        semantic.requestSync(false);
        audit.record("AI_SYNC", "ai", null, Map.of(), Map.of("status", "REQUESTED"));
        return accepted("Đã gửi yêu cầu đồng bộ thay đổi");
    }

    @PostMapping("/reindex")
    public ResponseEntity<Map<String, Object>> reindex() {
        semantic.requestSync(true);
        audit.record("AI_REINDEX", "ai", null, Map.of(), Map.of("status", "REQUESTED"));
        return accepted("Đã gửi yêu cầu reindex toàn bộ");
    }

    private static ResponseEntity<Map<String, Object>> accepted(String message) {
        return ResponseEntity.accepted().body(Map.of("message", message));
    }
}
