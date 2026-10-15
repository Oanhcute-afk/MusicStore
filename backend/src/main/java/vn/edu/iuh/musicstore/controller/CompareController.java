package vn.edu.iuh.musicstore.controller;

import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.ai.AiAssistantService;
import vn.edu.iuh.musicstore.service.*;
import java.util.*;

@RestController
@RequestMapping("/api/ai/compare")
public class CompareController {
    private final CatalogService catalog;
    private final AiAssistantService ai;
    private final CurrentUser current;
    public CompareController(CatalogService catalog, AiAssistantService ai, CurrentUser current) {
        this.catalog = catalog;
        this.ai = ai;
        this.current = current;
    }

    public record Selection(List<Long> ids, String purpose) {
        public Selection(List<Long> ids) {
            this(ids, null);
        }
    }

    @PostMapping
    public Object compare(@RequestBody Selection selection, @RequestHeader(value = "X-Guest-Token", required = false) String guest) {
        if (selection == null || selection.ids() == null || selection.ids().size() < 2 || selection.ids().size() > 3
            || selection.ids().stream().anyMatch(id -> id == null || id <= 0) || new HashSet<>(selection.ids()).size() != selection.ids()
            .size())
            throw ErrorUtil.bad("Chọn 2–3 nhạc cụ khác nhau");
        List<Map<String, Object>> facts = new ArrayList<>();
        for (Long id : selection.ids()) {
            Object d = catalog.detail(id);
            if (!(d instanceof Map<?, ?> map))
                throw ErrorUtil.notFound("Không thấy sản phẩm");
            Map<String, Object> f = new LinkedHashMap<>();
            for (var e : map.entrySet())
                f.put(String.valueOf(e.getKey()), e.getValue());
            if (!(f.get("id") instanceof Number number) || number.longValue() != id.longValue())
                throw ErrorUtil.bad("Dữ liệu sản phẩm không khớp yêu cầu");
            facts.add(f);
        }
        var u = current.optional();
        String session;
        if (u != null)
            session = "account:" + u.getId();
        else {
            try {
                session = "guest:" + UUID.fromString(guest);
            } catch (RuntimeException e) {
                throw ErrorUtil.bad("Thiếu mã phiên khách");
            }
        }
        return selection.purpose() == null || selection.purpose().isBlank() ? ai.compareVerified(facts, session) : ai.compareVerified(facts,
            session, selection.purpose());
    }
}
