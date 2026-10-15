package vn.edu.iuh.musicstore.ai;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;
import java.util.*;

@Service
public class AiRequestMetrics {
    private final JdbcTemplate db;
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(AiRequestMetrics.class);
    public AiRequestMetrics(JdbcTemplate db) {
        this.db = db;
    }

    public void record(AiRequestTrace trace, boolean completed) {
        try {
            db.update("INSERT INTO ai_request_metrics(duration_ms,outcome,used_gemini,used_catalog,used_redis,cached) VALUES(?,?,?,?,?,?)",
                trace.duration(), trace.outcome(completed), trace.calledGemini(), trace.usedCatalog(), trace.usedRedis(),
                trace.isCached());
        } catch (RuntimeException e) {
            LOG.warn("AI metrics write failed: {}", e.getClass().getSimpleName());
        }
    }

    public Map<String, Object> summary() {
        String window = " FROM ai_request_metrics WHERE created_at>=DATE_SUB(NOW(6),INTERVAL 24 HOUR)";
        var result = new LinkedHashMap<String, Object>(db.queryForMap("SELECT COUNT(*) total,COALESCE(SUM(outcome='SUCCESS'),0) succeeded,COALESCE(SUM(outcome<>'SUCCESS'),0) errors,COALESCE(SUM(outcome='TIMEOUT'),0) timeouts,COALESCE(SUM(used_gemini),0) gemini,COALESCE(SUM(used_catalog),0) catalog,COALESCE(SUM(used_redis),0) redis,COALESCE(SUM(cached),0) cached"
            + window));
        long count = ((Number) result.get("total")).longValue();
        Long p95 = count == 0 ? null : db.queryForObject("SELECT duration_ms" + window + " ORDER BY duration_ms LIMIT 1 OFFSET ?",
            Long.class, Math.max(0, (long) Math.ceil(count * .95) - 1));
        result.put("p95Ms", p95);
        result.put("hourly", db.queryForList("SELECT DATE_FORMAT(created_at,'%Y-%m-%d %H:00') hour,ROUND(AVG(duration_ms)) avgMs,COUNT(*) total"
            + window + " GROUP BY DATE_FORMAT(created_at,'%Y-%m-%d %H:00') ORDER BY hour"));
        return result;
    }

    @Scheduled(fixedDelay = 3600000)
    public void cleanup() {
        try {
            db.update("DELETE FROM ai_request_metrics WHERE created_at<DATE_SUB(NOW(6),INTERVAL 30 DAY)");
        } catch (RuntimeException e) {
            LOG.warn("AI metrics cleanup failed: {}", e.getClass().getSimpleName());
        }
    }
}
