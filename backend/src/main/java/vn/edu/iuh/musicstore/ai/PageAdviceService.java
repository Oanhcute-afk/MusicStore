package vn.edu.iuh.musicstore.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import vn.edu.iuh.musicstore.repository.ArticleRepository;
import vn.edu.iuh.musicstore.service.CatalogService;
import vn.edu.iuh.musicstore.service.ErrorUtil;
import java.time.Instant;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/** Read-only page grounding, independent from the catalog search/budget pipeline. */
@Service
public class PageAdviceService {
    private final CatalogService catalog;
    private final ArticleRepository articles;
    private final JdbcTemplate db;
    private final ObjectMapper mapper;
    private final AiAssistantService ai;
    private final LinkedHashMap<String, Memory> memories = new LinkedHashMap<>(16, .75f, true);
    private record Cached(String question, String fingerprint, String reply, Instant expires) {}

    private record Memory(String history, Instant expires, Cached cached) {}

    public PageAdviceService(CatalogService catalog, ArticleRepository articles, JdbcTemplate db, ObjectMapper mapper,
        AiAssistantService ai) {
        this.catalog = catalog;
        this.articles = articles;
        this.db = db;
        this.mapper = mapper;
        this.ai = ai;
    }

    private static String clip(String s, int n) {
        return PageAdviceSupport.clip(s, n);
    }

    private synchronized Memory memory(String key) {
        memories.entrySet().removeIf(e -> !e.getValue().expires().isAfter(Instant.now()));
        return memories.get(key);
    }

    private String history(String key) {
        var m = memory(key);
        return m == null ? "" : m.history();
    }

    private synchronized void remember(String key, String question, String answer, Cached cached, boolean product) {
        int limit = product ? 3200 : 12000;
        String h = history(key) + "\nKhách: " + question + "\nTrợ lý: " + clip(answer, product ? 1300 : 3500);
        if (h.length() > limit)
            h = h.substring(h.length() - limit);
        memories.put(key, new Memory(h, Instant.now().plusSeconds(1800), cached));
        while (memories.size() > 500)
            memories.remove(memories.keySet().iterator().next());
    }

    @org.springframework.scheduling.annotation.Scheduled(fixedDelay = 60000)
    public synchronized void pruneMemory() {
        memories.entrySet().removeIf(e -> !e.getValue().expires().isAfter(Instant.now()));
    }

    public synchronized void clearHistory(String prefix) {
        memories.keySet().removeIf(k -> k.startsWith(prefix));
    }

    public synchronized boolean needsHistory(String session, Long product, Long article) {
        return memory(session + (product != null ? ":product:" + product : ":article:" + article)) == null;
    }

    public synchronized void restoreHistory(String session, Long product, Long article, List<Map<String, Object>> turns) {
        String key = session + (product != null ? ":product:" + product : ":article:" + article);
        if (memory(key) != null)
            return;
        for (var t : turns) {
            Object p = t.get("page_product_id"), a = t.get("page_article_id");
            if (Objects.equals(product, p instanceof Number n ? n.longValue() : null) && Objects.equals(article,
                a instanceof Number n ? n.longValue() : null))
                remember(key, Objects.toString(t.get("question"), ""), Objects.toString(t.get("reply"), ""),
                    null, product != null);
        }
    }

    public Map<String, Object> answer(String question, String conversationId, Long productId, Long articleId) {
        if (question == null || question.isBlank() || question.length() > 500)
            throw ErrorUtil.bad("Câu hỏi phải từ 1 đến 500 ký tự");
        if ((productId == null) == (articleId == null))
            throw ErrorUtil.bad("Chọn đúng một sản phẩm hoặc bài viết");
        if (productId != null) {
            if (productId <= 0)
                throw ErrorUtil.bad("Mã sản phẩm không hợp lệ");
            return product(question, conversationId + ":product:" + productId, productId);
        }
        if (articleId <= 0)
            throw ErrorUtil.bad("Mã bài viết không hợp lệ");
        return article(question, conversationId + ":article:" + articleId, articleId);
    }

    private Map<String, Object> product(String question, String key, Long id) {
        // Live price/stock and active status. No full detail endpoint, image scan or review entity hydration.
        Map<String, Object> facts = new LinkedHashMap<>(catalog.pageAdviceDetail(id));
        String name = String.valueOf(facts.get("name"));
        if (AiConversationContext.reset(AiPriceConstraint.normalize(question).trim())) {
            synchronized (this) {
                memories.remove(key);
            }
            return result("page-catalog", "Đã bắt đầu lại tư vấn về " + name + ".", "product", name, false);
        }
        String direct = PageAdviceSupport.direct(question, facts);
        if (direct != null) {
            remember(key, question, direct, null, true);
            return result("page-catalog", direct, "product", name, false);
        }
        facts.put("attributes", db.queryForList("""
            SELECT a.name AS name, v.attribute_value AS value FROM product_attribute_values v
            JOIN product_attributes a ON a.id=v.attribute_id WHERE v.product_id=? ORDER BY a.id
            """,
            id));
        Map<String, Object> rating = db.queryForMap("SELECT COUNT(*) AS ratingCount, COALESCE(AVG(rating),0) AS ratingAverage FROM reviews WHERE product_id=? AND is_visible=TRUE",
            id);
        facts.put("ratingCount", rating.get("ratingCount"));
        facts.put("ratingAverage", rating.get("ratingAverage"));
        var rows = db.queryForList("SELECT content_json FROM product_editorials WHERE product_id=?", String.class,
            id);
        String raw = rows.isEmpty() ? "" : Objects.toString(rows.get(0), "");
        Map<String, Object> editorial = Map.of();
        if (!raw.isBlank())
            try {
                var parsed = mapper.readValue(raw, new TypeReference<Map<String, Object>>() {});
                if (parsed != null)
                    editorial = parsed;
            } catch (JsonProcessingException ex) {
                /* optional editorial; live product facts still usable */
            }
        String local = PageAdviceSupport.local(question, facts, editorial);
        if (local != null) {
            remember(key, question, local, null, true);
            return result("page-catalog", local, "product", name, false);
        }
        // Cache only a repeat of the last successful question within this same page/session.
        // Always load current facts first, and invalidate on ANY change to editorial, price, attributes, stock or ratings.
        String reply = null, fingerprint = null;
        boolean truncated = false;
        try {
            Map<String, Object> compact = PageAdviceSupport.compact(facts, editorial);
            truncated = Boolean.TRUE.equals(compact.get("contentTruncated"));
            String json = mapper.writeValueAsString(compact);
            fingerprint = digest(mapper.writeValueAsString(facts) + "\n" + raw);
            Memory m = memory(key);
            Cached cached = m == null ? null : m.cached();
            if (cached != null && cached.expires().isAfter(Instant.now()) && cached.question().equals(question.strip())
                && cached.fingerprint().equals(fingerprint)) {
                return result("page-gemini", cached.reply(), "product", name, true);
            }
            reply = ai.pageGemini("product", question, json, m == null ? "" : m.history());
        } catch (JsonProcessingException ex) {
            /* verified fallback */
        }
        String mode = reply == null ? "page-catalog" : "page-gemini";
        Cached cached = null;
        if (reply == null) {
            reply = "Gemini chưa phản hồi kịp hoặc hiện đang bận. Dưới đây là thông tin hiện tại từ MusicStore (chưa phải phân tích riêng cho câu hỏi của bạn).\n\n"
                + PageAdviceSupport.overview(facts, editorial);
        } else {
            reply = "Nhạc cụ: " + name + "\n\n" + reply;
            if (truncated)
                reply += "\n\nLưu ý: AI nhận bản rút gọn của dữ liệu chi tiết; xem thông tin đầy đủ trên trang sản phẩm.";
            // Bound cache entries as well as history. Do not cache errors or fallback responses.
            if (fingerprint != null && reply.length() <= 12000)
                cached = new Cached(question.strip(), fingerprint, reply, Instant.now().plusSeconds(120));
        }
        remember(key, question, reply, cached, true);
        return result(mode, reply, "product", name, false);
    }

    private Map<String, Object> article(String question, String key, Long articleId) {
        var article = articles.findById(articleId).filter(a -> "PUBLISHED".equals(a.getStatus())).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy bài viết đã xuất bản"));
        String name = article.getTitle(), body = Objects.toString(article.getContent(), "");
        boolean truncated = body.length() > 48000;
        Map<String, Object> facts = new LinkedHashMap<>();
        facts.put("id", articleId);
        facts.put("title", name);
        facts.put("summary", article.getSummary());
        facts.put("content", clip(body, 48000));
        facts.put("contentTruncated", truncated);
        String normalized = AiPriceConstraint.normalize(question).trim();
        if (AiConversationContext.reset(normalized)) {
            synchronized (this) {
                memories.remove(key);
            }
            return result("page-catalog", "Đã bắt đầu lại tư vấn về " + name + ".", "article", name, false);
        }
        if (normalized.matches(".*(?:toi dang xem (?:nhac cu|san pham|dan|bai viet) gi|(?:nhac cu|san pham|bai viet) (?:dang xem|nay) la gi).*")) {
            String reply = "Bạn đang đọc bài viết: " + name + ".";
            remember(key, question, reply, null, false);
            return result("page-catalog", reply, "article", name, false);
        }
        String reply = null;
        try {
            reply = ai.pageGemini("article", question, mapper.writeValueAsString(facts), history(key));
        } catch (JsonProcessingException ex) {
            /* verified fallback */
        }
        String mode = reply == null ? "page-catalog" : "page-gemini";
        if (reply == null)
            reply = "Gemini chưa phản hồi; dưới đây là thông tin xác thực của trang đang xem.\n\nBài viết bạn đang đọc: "
                + name + ".\n\nTóm tắt có sẵn của bài viết: " + Objects.toString(article.getSummary(), "Chưa có tóm tắt.")
                + "\n\nTrích đoạn mở đầu (không phải bản tóm tắt AI):\n" + clip(body, 1800);
        else
            reply = "Bài viết: " + name + "\n\n" + reply;
        if (truncated)
            reply += "\n\nLưu ý: nội dung rất dài nên AI chỉ nhận phần dữ liệu trong giới hạn xử lý.";
        remember(key, question, reply, null, false);
        return result(mode, reply, "article", name, false);
    }

    private static String digest(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private Map<String, Object> result(String mode, String reply, String type, String name, boolean cached) {
        return Map.of("mode", mode, "aiEnabled", ai.enabled(), "reply", reply, "products", List.of(), "orderIntent",
            false, "pageType", type, "pageTitle", name, "cached", cached);
    }
}
