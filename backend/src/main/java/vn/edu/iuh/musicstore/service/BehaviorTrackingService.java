package vn.edu.iuh.musicstore.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.iuh.musicstore.model.User;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.LinkedHashMap;

/** Consent-based behavior records and persistent, auditable per-product interest scores. */
@Service
public class BehaviorTrackingService {
    private static final Logger log = LoggerFactory.getLogger(BehaviorTrackingService.class);
    private final JdbcTemplate jdbc;
    private final CurrentUser current;
    private final int retentionDays;
    private TransactionTemplate transaction;
    // Retained for existing coursework unit tests.
    public BehaviorTrackingService(JdbcTemplate jdbc, CurrentUser current, int retentionDays) {
        this.jdbc = jdbc;
        this.current = current;
        this.retentionDays = Math.max(7, Math.min(365, retentionDays));
    }

    @Autowired
    public BehaviorTrackingService(JdbcTemplate jdbc, CurrentUser current,
        PlatformTransactionManager manager,
    @Value("${app.ai.behavior.retention-days:90}") int retentionDays) {
        this(jdbc, current, retentionDays);
        transaction = new TransactionTemplate(manager);
        // Tracking must not be part of, or roll back, a customer's checkout transaction.
        transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    private String hashVisitor(String guestToken) {
        try {
            UUID.fromString(guestToken);
            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(guestToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (RuntimeException | java.security.NoSuchAlgorithmException e) {
            return null;
        }
    }

    private record Subject(String field, Object value, String key) {}

    private Subject subject(String guestToken) {
        User user = current.optional();
        if (user != null)
            return new Subject("user_id", user.getId(), "U:" + user.getId());
        String hash = hashVisitor(guestToken);
        return new Subject("visitor_hash", hash, hash == null ? null : "V:" + hash);
    }

    private static int weight(String eventType) {
        return switch (eventType) {
            case "PAYMENT_COMPLETED" -> 8;
            case "ORDER_PLACED" -> 6;
            case "REVIEW_CREATED" -> 4;
            case "ADD_TO_CART" -> 3;
            default -> 1;
        };
    }

    public void record(String eventType, Long productId, Integer qty, String keyword,
        String guestToken, String consent) {
        // Fix logic: bắt buộc kiểm tra consent=true ở tầng service để không bao giờ ghi nhận hành vi khi người dùng từ chối theo dõi
        if (!"true".equalsIgnoreCase(consent))
            return;
        if (!Set.of("SEARCH", "PRODUCT_VIEW", "ADD_TO_CART", "ORDER_PLACED", "PAYMENT_COMPLETED", "REVIEW_CREATED")
            .contains(eventType))
            return;
        Subject owner = subject(guestToken);
        if (owner.key() == null)
            return;
        String safeKeyword = keyword == null ? null : keyword.strip();
        // Fix logic: lọc bỏ từ khóa chứa email (@) hoặc chuỗi >= 9 chữ số (SĐT/CCCD) để tránh lưu dữ liệu cá nhân nhạy cảm (PII) vào bảng tracking
        if (safeKeyword != null && (safeKeyword.isEmpty() || safeKeyword.length() > 120
            || safeKeyword.contains("@") || safeKeyword.matches(".*\\d{9,}.*")))
            return;
        Runnable save = () -> {
            jdbc.update("""
                INSERT INTO user_behavior_events
                    (user_id, visitor_hash, event_type, product_id, quantity, search_keyword)
                VALUES (?, ?, ?, ?, ?, ?)
                """,
                owner.field().equals("user_id") ? owner.value() : null,
                owner.field().equals("visitor_hash") ? owner.value() : null,
                eventType, productId, qty, safeKeyword);
            // SEARCH without matched product remains an event but has no product preference score.
            if (productId != null) {
                jdbc.update("""
                    INSERT INTO user_interest_scores
                        (subject_key, user_id, visitor_hash, product_id, score,
                         search_count, view_count, cart_count, order_count, review_count, payment_count, last_event_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP(6))
                    ON DUPLICATE KEY UPDATE
                        score = score + VALUES(score),
                        search_count = search_count + VALUES(search_count),
                        view_count = view_count + VALUES(view_count),
                        cart_count = cart_count + VALUES(cart_count),
                        order_count = order_count + VALUES(order_count),
                        review_count = review_count + VALUES(review_count),
                        payment_count = payment_count + VALUES(payment_count),
                        last_event_at = CURRENT_TIMESTAMP(6), updated_at = CURRENT_TIMESTAMP(6)
                    """,
                    owner.key(), owner.field().equals("user_id") ? owner.value() : null,
                    owner.field().equals("visitor_hash") ? owner.value() : null,
                    productId, weight(eventType),
                    "SEARCH".equals(eventType) ? 1 : 0,
                    "PRODUCT_VIEW".equals(eventType) ? 1 : 0,
                    "ADD_TO_CART".equals(eventType) ? 1 : 0,
                    "ORDER_PLACED".equals(eventType) ? 1 : 0,
                    "REVIEW_CREATED".equals(eventType) ? 1 : 0,
                    "PAYMENT_COMPLETED".equals(eventType) ? 1 : 0);
            }
        };
        try {
            if (transaction != null)
                transaction.executeWithoutResult(status -> save.run());
            else
                save.run();
        } catch (Exception ex) {
            // Missing/temporarily unavailable tracking must not break purchase or cart flow.
            log.warn("Không thể lưu hành vi/điểm sở thích; kiểm tra migration: {}", eventType);
        }
    }
    /** Exact scores saved in MariaDB; used for personalization ONLY with consent. */
    public Map<Long, Long> productScores(String guestToken, boolean consent) {
        if (!consent)
            return Map.of();
        Subject owner = subject(guestToken);
        if (owner.key() == null)
            return Map.of();
        Map<Long, Long> scores = new LinkedHashMap<>();
        jdbc.query("SELECT s.product_id, s.score FROM user_interest_scores s JOIN products p ON p.id=s.product_id JOIN categories c ON c.id=p.category_id AND c.is_active=1 LEFT JOIN brands b ON b.id=p.brand_id WHERE s.subject_key = ? AND p.is_active=1 AND (p.brand_id IS NULL OR b.is_active=1)",
            rs -> {
            scores.put(rs.getLong("product_id"), rs.getLong("score"));
        }, owner.key());
        return scores;
    }

    public Map<Long, Long> categoryScores(String guestToken, boolean consent) {
        if (!consent)
            return Map.of();
        Subject owner = subject(guestToken);
        if (owner.key() == null)
            return Map.of();
        Map<Long, Long> scores = new LinkedHashMap<>();
        jdbc.query("""
                SELECT p.category_id AS category_id, SUM(s.score) AS score
                FROM user_interest_scores s JOIN products p ON p.id = s.product_id
                JOIN categories c ON c.id=p.category_id AND c.is_active=1 LEFT JOIN brands b ON b.id=p.brand_id
                WHERE s.subject_key = ? AND p.is_active=1 AND (p.brand_id IS NULL OR b.is_active=1) GROUP BY p.category_id
                """,
            rs -> {
            scores.put(rs.getLong("category_id"), rs.getLong("score"));
        }, owner.key());
        return scores;
    }

    public Map<String, Object> profile(String guestToken) {
        Subject owner = subject(guestToken);
        if (owner.key() == null)
            return Map.of("events", 0, "topCategories", List.of(), "topProducts", List.of());
        String clause = owner.field() + " = ? AND e.created_at >= DATE_SUB(NOW(), INTERVAL ? DAY)";
        List<Map<String, Object>> kinds = jdbc.queryForList("""
            SELECT e.event_type, COUNT(*) AS total FROM user_behavior_events e
            WHERE e.%s GROUP BY e.event_type
            """.formatted(clause),
            owner.value(), retentionDays);
        List<Map<String, Object>> categories = jdbc.queryForList("""
            SELECT c.id AS categoryId, c.name AS category, SUM(s.score) AS score
            FROM user_interest_scores s
            JOIN products p ON p.id = s.product_id
            JOIN categories c ON c.id = p.category_id AND c.is_active=1
            LEFT JOIN brands b ON b.id=p.brand_id
            WHERE s.subject_key = ? AND p.is_active=1 AND (p.brand_id IS NULL OR b.is_active=1)
            GROUP BY c.id, c.name ORDER BY score DESC LIMIT 5
            """,
            owner.key());
        List<Map<String, Object>> products = jdbc.queryForList("""
            SELECT p.id AS productId, p.name, s.score, s.search_count AS searchCount,
                   s.view_count AS viewCount, s.cart_count AS cartCount,
                   s.order_count AS orderCount, s.review_count AS reviewCount,
                   s.payment_count AS paymentCount,
                   s.updated_at AS updatedAt
            FROM user_interest_scores s JOIN products p ON p.id = s.product_id
            JOIN categories c ON c.id=p.category_id AND c.is_active=1 LEFT JOIN brands b ON b.id=p.brand_id
            WHERE s.subject_key = ? AND p.is_active=1 AND (p.brand_id IS NULL OR b.is_active=1) ORDER BY s.score DESC, s.updated_at DESC LIMIT 10
            """,
            owner.key());
        long total = kinds.stream().mapToLong(m -> ((Number) m.get("total")).longValue()).sum();
        return Map.of("events", total, "byEvent", kinds,
            "topCategories", categories, "topProducts", products,
            "retentionDays", retentionDays);
    }

    public String safePromptContext(String guestToken, boolean consent) {
        if (!consent)
            return "Người dùng không đồng ý cá nhân hóa. Không sử dụng lịch sử hành vi.";
        Map<String, Object> info = profile(guestToken);
        return "Sở thích đã đồng ý (không chứa thông tin nhạy cảm): danh mục "
            + info.get("topCategories") + "; sản phẩm kèm điểm quan tâm "
            + info.get("topProducts") + ". Đây là tín hiệu gợi ý, không tự quyết định mua.";
    }

    public int deleteMine(String guestToken) {
        Subject owner = subject(guestToken);
        if (owner.key() == null)
            return 0;
        String browserHash = hashVisitor(guestToken);
        java.util.function.Supplier<Integer> delete = () -> {
            jdbc.update("DELETE FROM user_interest_scores WHERE subject_key = ?", owner.key());
            int count = jdbc.update("DELETE FROM user_behavior_events WHERE "
                + owner.field() + " = ?", owner.value());
            // Also erase this browser's anonymous history if the user has since logged in.
            if (owner.field().equals("user_id") && browserHash != null) {
                jdbc.update("DELETE FROM user_interest_scores WHERE subject_key = ?", "V:" + browserHash);
                count += jdbc.update("DELETE FROM user_behavior_events WHERE visitor_hash = ?", browserHash);
            }
            return count;
        };
        if (transaction != null)
            return transaction.execute(status -> delete.get());
        return delete.get();
    }

    @Scheduled(cron = "0 15 3 * * *")
    public void scheduledCleanup() {
        cleanup();
    }
    /** Rebuild scores from retained events so expired interactions no longer influence AI. */
    public int cleanup() {
        Runnable rebuild = () -> {
            jdbc.update("DELETE FROM user_interest_scores");
            jdbc.update("""
                INSERT INTO user_interest_scores
                    (subject_key, user_id, visitor_hash, product_id, score,
                     search_count, view_count, cart_count, order_count, review_count, payment_count,
                     last_event_at, created_at, updated_at)
                SELECT CASE WHEN e.user_id IS NOT NULL THEN CONCAT('U:', e.user_id)
                            ELSE CONCAT('V:', e.visitor_hash) END,
                       e.user_id, e.visitor_hash, e.product_id,
                       SUM(CASE e.event_type WHEN 'PAYMENT_COMPLETED' THEN 8
                           WHEN 'ORDER_PLACED' THEN 6
                           WHEN 'ADD_TO_CART' THEN 3 WHEN 'REVIEW_CREATED' THEN 4 ELSE 1 END),
                       SUM(e.event_type='SEARCH'), SUM(e.event_type='PRODUCT_VIEW'),
                       SUM(e.event_type='ADD_TO_CART'), SUM(e.event_type='ORDER_PLACED'),
                       SUM(e.event_type='REVIEW_CREATED'), SUM(e.event_type='PAYMENT_COMPLETED'),
                       MAX(e.created_at), MIN(e.created_at), CURRENT_TIMESTAMP(6)
                  FROM user_behavior_events e
                 WHERE e.product_id IS NOT NULL AND (e.user_id IS NOT NULL OR e.visitor_hash IS NOT NULL)
                 GROUP BY CASE WHEN e.user_id IS NOT NULL THEN CONCAT('U:', e.user_id)
                               ELSE CONCAT('V:', e.visitor_hash) END,
                          e.user_id, e.visitor_hash, e.product_id
                """);
        };
        if (transaction != null) {
            return transaction.execute(status -> {
                int removed = jdbc.update("DELETE FROM user_behavior_events WHERE created_at < DATE_SUB(NOW(), INTERVAL ? DAY)",
                    retentionDays);
                rebuild.run();
                return removed;
            });
        }
        int removed = jdbc.update("DELETE FROM user_behavior_events WHERE created_at < DATE_SUB(NOW(), INTERVAL ? DAY)",
            retentionDays);
        rebuild.run();
        return removed;
    }
}
