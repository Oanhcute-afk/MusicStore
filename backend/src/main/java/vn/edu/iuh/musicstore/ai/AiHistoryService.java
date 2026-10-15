package vn.edu.iuh.musicstore.ai;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.scheduling.annotation.Scheduled;
import vn.edu.iuh.musicstore.service.ErrorUtil;
import java.util.*;

/** Opt-in text history. Do not persist checkout drafts, addresses, tokens, product-card snapshots or provider secrets. */
@Service
public class AiHistoryService {
    private final JdbcTemplate db;
    public AiHistoryService(JdbcTemplate db) {
        this.db = db;
    }

    private static final String LIVE = "updated_at>=CURRENT_TIMESTAMP(6)-INTERVAL 30 DAY";
    public static String uuid(String id) {
        try {
            return UUID.fromString(id).toString();
        } catch (RuntimeException ex) {
            throw ErrorUtil.bad("Mã hội thoại không hợp lệ");
        }
    }

    public boolean enabled(Long userId) {
        return Boolean.TRUE.equals(db.query("SELECT enabled FROM ai_history_preferences WHERE user_id=?", rs -> rs.next()
            && rs.getBoolean(1), userId));
    }

    private void lock(Long user) {
        db.queryForObject("SELECT id FROM users WHERE id=? FOR UPDATE", Long.class, user);
    }

    @Transactional
    public void setting(Long user, boolean on) {
        lock(user);
        db.update("INSERT INTO ai_history_preferences(user_id,enabled) VALUES(?,?) ON DUPLICATE KEY UPDATE enabled=VALUES(enabled)",
            user, on);
        if (!on)
            db.update("DELETE FROM ai_conversations WHERE user_id=?", user);
    }

    @Transactional
    public void start(Long user, String id, String title) {
        id = uuid(id);
        lock(user);
        if (!enabled(user))
            throw ErrorUtil.bad("Lưu lịch sử đang tắt");
        db.update("DELETE FROM ai_conversations WHERE user_id=? AND NOT (" + LIVE + ")", user);
        String t = title == null || title.isBlank() ? "Cuộc trò chuyện mới" : title.strip();
        if (t.length() > 150)
            t = t.substring(0, 150);
        db.update("INSERT IGNORE INTO ai_conversations(user_id,conversation_id,title) VALUES(?,?,?)", user,
            id, t);
        var excess = db.queryForList("SELECT conversation_id FROM ai_conversations WHERE user_id=? AND conversation_id<>? ORDER BY updated_at DESC,conversation_id DESC LIMIT 1000000 OFFSET 49",
            String.class, user, id);
        for (String old : excess)
            db.update("DELETE FROM ai_conversations WHERE user_id=? AND conversation_id=?", user, old);
    }

    public List<Map<String, Object>> list(Long user) {
        if (!enabled(user))
            return List.of();
        return db.queryForList("SELECT conversation_id AS id,title,created_at,updated_at FROM ai_conversations WHERE user_id=? AND "
            + LIVE + " ORDER BY updated_at DESC,conversation_id DESC LIMIT 50", user);
    }

    public boolean exists(Long user, String id) {
        return enabled(user) && db.queryForObject("SELECT COUNT(*) FROM ai_conversations WHERE user_id=? AND conversation_id=? AND "
            + LIVE, Long.class, user, id) > 0;
    }

    public List<Map<String, Object>> recentTurns(Long user, String id, Long product, Long article) {
        id = uuid(id);
        if (!exists(user, id))
            return List.of();
        return db.queryForList("SELECT * FROM (SELECT id,question,reply,mode,page_product_id,page_article_id FROM ai_messages WHERE user_id=? AND conversation_id=? AND page_product_id <=> ? AND page_article_id <=> ? ORDER BY id DESC LIMIT 20) t ORDER BY id",
            user, id, product, article);
    }

    public List<Map<String, Object>> turns(Long user, String id) {
        id = uuid(id);
        if (!exists(user, id))
            return List.of();
        return db.queryForList("SELECT question,reply,mode,page_product_id,page_article_id,created_at,source_codes FROM ai_messages WHERE user_id=? AND conversation_id=? ORDER BY id",
            user, id);
    }

    @Transactional
    public void append(Long user, String id, String question, Long product, Long article, Map<String, Object> answer) {
        if (id == null)
            return;
        lock(user);
        if (!exists(user, id))
            return;
        String reply = Objects.toString(answer.get("reply"), "");
        if (reply.isBlank())
            return;
        reply = reply.substring(0, Math.min(12000, reply.length()));
        String mode = Objects.toString(answer.get("mode"), "catalog");
        mode = mode.substring(0, Math.min(40, mode.length()));
        String codes = answer.get("sources") instanceof List<?> s ? s.stream().map(String::valueOf).filter(x -> Set.of("MARIADB",
            "REDIS_VECTOR", "GEMINI", "GEMINI_CACHED").contains(x)).collect(java.util.stream.Collectors.joining(",")) : null;
        db.update("INSERT INTO ai_messages(user_id,conversation_id,question,reply,mode,page_product_id,page_article_id,source_codes) VALUES(?,?,?,?,?,?,?,?)",
            user, id, question, reply, mode, product, article, codes);
        db.update("UPDATE ai_conversations SET updated_at=CURRENT_TIMESTAMP(6),title=CASE WHEN title='Cuộc trò chuyện MusicStore' THEN ? ELSE title END WHERE user_id=? AND conversation_id=?",
            question.substring(0, Math.min(150, question.length())), user, id);
        var excess = db.queryForList("SELECT id FROM ai_messages WHERE user_id=? AND conversation_id=? ORDER BY id DESC LIMIT 1000000 OFFSET 60",
            Long.class, user, id);
        for (Long n : excess)
            db.update("DELETE FROM ai_messages WHERE id=? AND user_id=?", n, user);
    }

    @Transactional
    public void delete(Long user, String id) {
        lock(user);
        db.update("DELETE FROM ai_conversations WHERE user_id=? AND conversation_id=?", user, uuid(id));
    }

    @Transactional
    public void rename(Long user, String id, String title) {
        if (title == null || title.isBlank() || title.strip().length() > 150)
            throw ErrorUtil.bad("Tên từ 1–150 ký tự");
        if (db.update("UPDATE ai_conversations SET title=? WHERE user_id=? AND conversation_id=? AND " + LIVE,
            title.strip(), user, uuid(id)) == 0)
            throw ErrorUtil.notFound("Không thấy hội thoại");
    }

    @Scheduled(fixedDelay = 3600000)
    @Transactional
    public void prune() {
        db.update("DELETE FROM ai_conversations WHERE NOT (" + LIVE + ")");
        db.update("DELETE FROM ai_order_drafts WHERE status='DRAFT' AND order_id IS NULL AND expires_at<CURRENT_TIMESTAMP(6)-INTERVAL 1 DAY");
    }
}
