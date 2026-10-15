package vn.edu.iuh.musicstore.controller;

import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.ai.*;
import vn.edu.iuh.musicstore.service.*;
import java.util.*;

@RestController
@RequestMapping("/api/ai/history")
public class AiHistoryController {
    private final CurrentUser current;
    private final AiHistoryService history;
    private final AiAssistantService ai;
    private final PageAdviceService pages;
    public AiHistoryController(CurrentUser current, AiHistoryService history, AiAssistantService ai, PageAdviceService pages) {
        this.current = current;
        this.history = history;
        this.ai = ai;
        this.pages = pages;
    }

    private Long user() {
        var u = current.get();
        if (!"CUSTOMER".equals(u.getRole()))
            throw ErrorUtil.forbidden();
        return u.getId();
    }

    @GetMapping("/settings")
    public Object settings() {
        return Map.of("enabled", history.enabled(user()), "retentionDays", 30, "maxConversations", 50, "maxTurns",
            60);
    }

    @PutMapping("/settings")
    public Object settings(@RequestBody Map<String, Boolean> body) {
        if (body.get("enabled") == null)
            throw ErrorUtil.bad("Thiếu lựa chọn lưu lịch sử");
        Long u = user();
        history.setting(u, body.get("enabled"));
        if (!body.get("enabled")) {
            ai.clearHistory("account:" + u + ":");
            pages.clearHistory("account:" + u + ":");
        }
        return settings();
    }

    @GetMapping
    public Object list() {
        return history.list(user());
    }

    @PostMapping("/{id}")
    public void start(@PathVariable String id, @RequestBody Map<String, String> body) {
        history.start(user(), id, body.get("title"));
    }

    @GetMapping("/{id}")
    public Object get(@PathVariable String id) {
        Long u = user();
        String k = AiHistoryService.uuid(id);
        if (!history.exists(u, k))
            throw ErrorUtil.notFound("Không thấy hội thoại");
        return history.turns(u, k);
    }

    @PutMapping("/{id}/title")
    public void rename(@PathVariable String id, @RequestBody Map<String, String> body) {
        history.rename(user(), id, body.get("title"));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable String id) {
        Long u = user();
        String k = AiHistoryService.uuid(id);
        history.delete(u, k);
        String prefix = "account:" + u + ":" + k;
        ai.clearHistory(prefix);
        pages.clearHistory(prefix);
    }
}
