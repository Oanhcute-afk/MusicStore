package vn.edu.iuh.musicstore.ai;

import jakarta.annotation.PreDestroy;
import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Value;
import java.util.LinkedHashMap;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.*;

/** Admin-only live probes, isolated from customer chat and Auto Sync. */
@Service
public class AiSystemMonitorService {
    public record Probe(String status, Instant checkedAt, Long durationMs, String detail) {}

    @Value("${spring.ai.google.genai.chat.options.model:}")
    private String configuredModel;

    @Value("${spring.ai.google.genai.chat.options.temperature:}")
    private String temperature;

    @Value("${spring.ai.google.genai.embedding.text.options.model:}")
    private String embeddingModel;
    private volatile String responseModel;
    private final AiAssistantService ai;
    private final SemanticCatalogService semantic;
    // Each probe gets its own bounded worker; a slow provider cannot build an unbounded queue.
    private final ExecutorService coordinator = Executors.newSingleThreadExecutor(r -> daemon(r, "musicstore-ai-monitor"));
    private final ExecutorService chatWorker = worker("musicstore-monitor-chat");
    private final ExecutorService redisWorker = worker("musicstore-monitor-redis");
    private final ExecutorService vectorWorker = worker("musicstore-monitor-vector");
    private volatile boolean checking;
    private long lastRequested;
    private volatile Probe gemini = unchecked(), redis = unchecked(), vector = unchecked();
    public AiSystemMonitorService(AiAssistantService ai, SemanticCatalogService semantic) {
        this.ai = ai;
        this.semantic = semantic;
    }

    private static Thread daemon(Runnable r, String name) {
        Thread t = new Thread(r, name);
        t.setDaemon(true);
        return t;
    }

    private static ExecutorService worker(String name) {
        return new ThreadPoolExecutor(1, 1, 30, TimeUnit.SECONDS, new SynchronousQueue<>(), r -> daemon(r,
            name), new ThreadPoolExecutor.AbortPolicy());
    }

    private static Probe unchecked() {
        return new Probe("NOT_CHECKED", null, null, "Chưa kiểm tra kết nối thực tế");
    }

    private static Probe disabled() {
        return new Probe("DISABLED", null, null, "Chưa bật hoặc chưa cấu hình");
    }

    private static Probe skipped() {
        return new Probe("SKIPPED", Instant.now(), null, "Chưa thử vector vì Redis PING chưa thành công");
    }

    private static Probe pending() {
        return new Probe("CHECKING", null, null, "Đang kiểm tra");
    }

    public Map<String, Object> status() {
        boolean chatConfigured = ai.enabled(), redisConfigured = semantic.redisConfigured(), vectorConfigured = semantic.enabled();
        var result = new LinkedHashMap<String, Object>(Map.of("geminiConfigured", chatConfigured, "redisConfigured",
            redisConfigured, "vectorConfigured", vectorConfigured,
            "checking", checking, "gemini", chatConfigured ? gemini : disabled(), "redis", redisConfigured
            ? redis : disabled(),
            "vector", vectorConfigured ? vector : disabled(), "sync", semantic.monitoring()));
        result.put("configuredModel", configuredModel);
        result.put("temperature", temperature);
        result.put("embeddingModel", embeddingModel);
        result.put("responseModel", chatConfigured && "UP".equals(gemini.status()) ? responseModel : null);
        return result;
    }

    public synchronized void requestProbe() {
        if (checking)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Đang kiểm tra kết nối");
        long now = System.currentTimeMillis();
        if (now - lastRequested < 30000)
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Vui lòng cách hai lần kiểm tra ít nhất 30 giây");
        checking = true;
        lastRequested = now;
        responseModel = null;
        gemini = pending();
        redis = pending();
        vector = pending();
        try {
            coordinator.execute(() -> {
                try {
                    // Only called on explicit Admin action; never consumes Gemini quota on page refresh.
                    if (ai.enabled()) {
                        var actual = new java.util.concurrent.atomic.AtomicReference<String>();
                        Probe checked = run(chatWorker, () -> actual.set(ai.probeGemini()), 12, "Gemini đã phản hồi");
                        responseModel = "UP".equals(checked.status()) ? actual.get() : null;
                        gemini = checked;
                    } else
                        gemini = disabled();
                    redis = semantic.redisConfigured() ? run(redisWorker, semantic::probeRedis, 4, "Redis trả về PONG") : disabled();
                    vector = !semantic.enabled() ? disabled() : !"UP".equals(redis.status()) ? skipped() : run(vectorWorker,
                        semantic::probeVectorSearch, 12, "Truy vấn vector thành công (embedding + index)");
                } catch (RuntimeException ex) {
                    // Resolve unfinished cards even if a provider cannot be obtained.
                    Probe failed = new Probe("ERROR", Instant.now(), null, ex.getClass().getSimpleName());
                    if ("CHECKING".equals(gemini.status()))
                        gemini = failed;
                    if ("CHECKING".equals(redis.status()))
                        redis = failed;
                    if ("CHECKING".equals(vector.status()))
                        vector = failed;
                } finally {
                    checking = false;
                }
            });
        } catch (RejectedExecutionException ex) {
            checking = false;
            gemini = unchecked();
            redis = unchecked();
            vector = unchecked();
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Không thể khởi động kiểm tra");
        }
    }

    private static Probe run(ExecutorService executor, Runnable call, int seconds, String success) {
        long start = System.nanoTime();
        Future<?> future = null;
        String status, detail;
        try {
            future = executor.submit(call);
            future.get(seconds, TimeUnit.SECONDS);
            status = "UP";
            detail = success;
        } catch (TimeoutException ex) {
            status = "TIMEOUT";
            detail = "Không có phản hồi trong " + seconds + " giây";
        } catch (RejectedExecutionException ex) {
            status = "BUSY";
            detail = "Lần kiểm tra trước chưa giải phóng worker";
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            status = "ERROR";
            detail = "Kiểm tra bị gián đoạn";
        } catch (ExecutionException ex) {
            status = "ERROR";
            Throwable cause = ex.getCause();
            org.slf4j.LoggerFactory.getLogger(AiSystemMonitorService.class)
                .warn("AI monitor probe failed", cause == null ? ex : cause);
            detail = describeError(cause);
        } finally {
            if (future != null && !future.isDone())
                future.cancel(true);
        }
        return new Probe(status, Instant.now(), TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start), detail);
    }

    private static String describeError(Throwable cause) {
        if (cause == null) return "Không thể kết nối";
        Throwable leaf = cause;
        while (leaf.getCause() != null && leaf.getCause() != leaf) {
            leaf = leaf.getCause();
        }
        String name = leaf.getClass().getSimpleName();
        String msg = leaf.getMessage();
        if (msg == null || msg.isBlank()) {
            msg = cause.getMessage();
        }
        if (msg == null || msg.isBlank()) {
            return name;
        }
        String safe = msg
            .replaceAll("AIza[0-9A-Za-z_\\-]{20,}", "[REDACTED]")
            .replaceAll("(?i)(api[_-]?key|key|token)=[^&\\s]+", "$1=[REDACTED]")
            .replaceAll("\\s+", " ")
            .trim();
        if (safe.length() > 160) {
            safe = safe.substring(0, 160) + "…";
        }
        return name + ": " + safe;
    }

    @PreDestroy
    public void stop() {
        coordinator.shutdownNow();
        chatWorker.shutdownNow();
        redisWorker.shutdownNow();
        vectorWorker.shutdownNow();
    }
}
