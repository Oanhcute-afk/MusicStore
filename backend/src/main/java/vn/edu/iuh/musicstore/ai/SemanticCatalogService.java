package vn.edu.iuh.musicstore.ai;

import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Value;
import redis.clients.jedis.JedisPooled;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.iuh.musicstore.model.*;
import vn.edu.iuh.musicstore.repository.*;
import vn.edu.iuh.musicstore.service.CatalogService;
import java.util.*;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import jakarta.annotation.PreDestroy;
import org.slf4j.LoggerFactory;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantLock;

/** Semantic retrieval: Redis holds public catalog embeddings; MariaDB is the source of truth. */
@Service
public class SemanticCatalogService {
    private final ObjectProvider<VectorStore> provider;
    private final ObjectProvider<JedisPooled> jedisProvider;
    private final String manifestKey;
    private final ProductRepository products;
    private final CategoryRepository categories;
    private final BrandRepository brands;
    private final CatalogService catalog;
    private final JdbcTemplate jdbc;
    private final String prefix;
    private final ReentrantLock syncLock = new ReentrantLock();
    private final AtomicBoolean queued = new AtomicBoolean();
    private final AtomicBoolean initialSyncTriggered = new AtomicBoolean();
    private final VectorSyncTelemetry telemetry = new VectorSyncTelemetry();
    private long lastManualRequest;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "musicstore-vector-sync");
        t.setDaemon(true);
        return t;
    });
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger(SemanticCatalogService.class);
    public SemanticCatalogService(ObjectProvider<VectorStore> provider,
        ObjectProvider<JedisPooled> jedisProvider,
        ProductRepository products,
        CategoryRepository categories,
        BrandRepository brands,
        CatalogService catalog, JdbcTemplate jdbc,
    @Value("${app.ai.redis.prefix:musicstore:product-vector:}") String prefix,
    @Value("${app.ai.redis.manifest-key:musicstore:product-vector:known-ids:v1}")
        String manifestKey) {
        this.provider = provider;
        this.jedisProvider = jedisProvider;
        this.manifestKey = manifestKey;
        this.products = products;
        this.categories = categories;
        this.brands = brands;
        this.catalog = catalog;
        this.jdbc = jdbc;
        this.prefix = prefix;
    }

    public boolean enabled() {
        return provider.getIfAvailable() != null;
    }

    public Map<String, Object> search(String query, int limit) {
        if (query == null || query.isBlank() || query.length() > 160)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Từ khóa từ 1 đến 160 ký tự");
        int cap = Math.max(1, Math.min(limit, 10));
        VectorStore store = provider.getIfAvailable();
        if (store == null) {
            return Map.of("mode", "keyword-fallback", "semanticEnabled", false,
                "results", catalog.search(query.strip(), null, null, null, null, null, 0, cap).getContent());
        }
        List<Map<String, Object>> results = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        try {
            // So sánh vector để tìm kết quả
            List<Document> found = store.similaritySearch(SearchRequest.builder()
                .query(query.strip()).topK(Math.min(cap * 3, 30)).build());
            for (Document doc : found) {
                Object raw = doc.getMetadata().get("productId");
                if (raw == null)
                    continue;
                long id = Long.parseLong(String.valueOf(raw));
                if (!seen.add(id))
                    continue;
                Product product = products.findById(id).orElse(null);
                if (product == null || !Boolean.TRUE.equals(product.getIsActive()))
                    continue;
                if (product.getCategoryId() == null || categories.findById(product.getCategoryId()).filter(c -> Boolean.TRUE.equals(c.getIsActive()))
                    .isEmpty())
                    continue;
                if (product.getBrandId() != null && brands.findById(product.getBrandId()).filter(b -> Boolean.TRUE.equals(b.getIsActive()))
                    .isEmpty())
                    continue;
                results.add(catalog.summary(product));
                if (results.size() >= cap)
                    break;
            }
        } catch (RuntimeException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Không thể tìm kiếm vector. Kiểm tra Redis Stack, Gemini embedding và index.");
        }
        return Map.of("mode", "redis-vector", "semanticEnabled", true, "results", results);
    }
    /** Dedicated worker: sync once on startup instead of polling every 30s; manual sync stays available for Admin. */
    @EventListener(ApplicationReadyEvent.class)
    public void scheduleSync() {
        if (enabled() && initialSyncTriggered.compareAndSet(false, true))
            enqueue(false, "AUTO");
    }

    private boolean enqueue(boolean force, String source) {
        if (syncLock.isLocked() || !queued.compareAndSet(false, true))
            return false;
        try {
            worker.execute(() -> {
                try {
                    sync(force, source);
                } catch (RuntimeException ex) {
                    LOG.warn("MusicStore vector sync will retry: {}", ex.getClass().getSimpleName());
                } finally {
                    queued.set(false);
                }
            });
            return true;
        } catch (RejectedExecutionException ex) {
            queued.set(false);
            return false;
        }
    }
    /** Admin tasks share exactly the same worker and lock as Auto Sync. */
    public synchronized void requestSync(boolean force) {
        if (!enabled() || jedisProvider.getIfAvailable() == null)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Redis Vector Store chưa được cấu hình");
        long now = System.currentTimeMillis();
        if (now - lastManualRequest < 30000)
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Vui lòng cách hai lần đồng bộ thủ công ít nhất 30 giây");
        if (!enqueue(force, force ? "REINDEX" : "MANUAL"))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Đang đồng bộ vector, vui lòng thử lại sau");
        lastManualRequest = now;
    }

    public VectorSyncTelemetry.View monitoring() {
        return telemetry.view(queued.get() || syncLock.isLocked());
    }

    public boolean redisConfigured() {
        return jedisProvider.getIfAvailable() != null;
    }

    public void probeRedis() {
        JedisPooled jedis = jedisProvider.getIfAvailable();
        if (jedis == null || !"PONG".equalsIgnoreCase(jedis.ping()))
            throw new IllegalStateException("Redis ping failed");
    }

    public void probeVectorSearch() {
        VectorStore store = provider.getIfAvailable();
        if (store == null)
            throw new IllegalStateException("Vector Store disabled");
        // A successful query (even zero hits) verifies embeddings + Redis search/index.
        if (store.similaritySearch(SearchRequest.builder().query("musicstore piano").topK(1).build()) == null)
            throw new IllegalStateException("Missing search response");
    }

    @PreDestroy
    public void stopSync() {
        worker.shutdownNow();
    }

    public Map<String, Object> reindex() {
        if (!queued.compareAndSet(false, true))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Đang đồng bộ vector");
        try {
            return sync(true, "REINDEX");
        } finally {
            queued.set(false);
        }
    }

    Map<String, Object> syncChanges() {
        return sync(false, "MANUAL");
    }

    private Map<String, Object> sync(boolean force, String source) {
        if (!syncLock.tryLock()) {
            if ("AUTO".equals(source))
                return Map.of("mode", "busy");
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Đang đồng bộ vector, vui lòng thử lại sau");
        }
        int added = 0, updated = 0, removed = 0;
        java.time.Instant started = java.time.Instant.now();
        try {
            VectorStore store = provider.getIfAvailable();
            JedisPooled jedis = jedisProvider.getIfAvailable();
            if (store == null || jedis == null)
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Hãy bật profiles gemini,semantic và Redis Stack");
            // One committed SQL snapshot. Price/stock are deliberately absent from the embedding.
            var rows = jdbc.queryForList("""
                SELECT p.id,p.name,p.description,p.material,p.skill_level,p.origin,p.instrument_type,p.input_ports,p.output_ports,p.string_spec,p.mic_type,p.phantom_power,
                       c.name AS category,b.name AS brand,a.name AS attr_name,a.unit AS attr_unit,av.attribute_value,e.search_text,e.content_json
                FROM products p JOIN categories c ON c.id=p.category_id AND c.is_active=1
                LEFT JOIN brands b ON b.id=p.brand_id
                LEFT JOIN product_editorials e ON e.product_id=p.id
                LEFT JOIN product_attribute_values av ON av.product_id=p.id
                LEFT JOIN product_attributes a ON a.id=av.attribute_id
                WHERE p.is_active=1 AND (p.brand_id IS NULL OR b.is_active=1)
                ORDER BY p.id,a.id
                """);
            Map<String, StringBuilder> content = new LinkedHashMap<>();
            Map<String, String> productIds = new HashMap<>();
            Map<String, String> editorialVersions = new HashMap<>();
            for (var row : rows) {
                String id = row.get("id").toString();
                String uuid = VectorContent.id(id);
                productIds.put(uuid, id);
                editorialVersions.put(uuid, Objects.toString(row.get("content_json"), ""));
                StringBuilder text = content.computeIfAbsent(uuid, k -> new StringBuilder(VectorContent.base(row)));
                if (row.get("attr_name") != null)
                    text.append("; ").append(row.get("attr_name"))
                        .append(": ").append(Objects.toString(row.get("attribute_value"), ""))
                        .append(" ").append(Objects.toString(row.get("attr_unit"), ""));
            }
            String hashes = manifestKey + ":content-sha256:v2";
            Set<String> prior = new HashSet<>(jedis.smembers(manifestKey));
            Map<String, String> saved = jedis.hgetAll(hashes);
            prior.addAll(saved.keySet());
            // Check all current product keys and hashes. A manifest alone does not prove a vector exists.
            Map<String, String> expected = new LinkedHashMap<>();
            Set<String> existing = new HashSet<>(), synced = new HashSet<>();
            for (var entry : content.entrySet()) {
                String uuid = entry.getKey(), text = entry.getValue().toString();
                String version = editorialVersions.getOrDefault(uuid, "");
                String hash = VectorContent.hash(version.isBlank() ? text : text + ";editorial-sha256=" + VectorContent.hash(version));
                expected.put(uuid, hash);
                if (jedis.exists(prefix + uuid)) {
                    existing.add(uuid);
                    if (hash.equals(saved.get(uuid)))
                        synced.add(uuid);
                }
            }
            int obsolete = (int) prior.stream().filter(id -> !content.containsKey(id)).count();
            telemetry.progress(content.size(), synced.size(), obsolete);
            for (String uuid : prior) {
                if (content.containsKey(uuid))
                    continue;
                store.delete(List.of(uuid));
                if (jedis.exists(prefix + uuid))
                    throw new IllegalStateException("Vector deletion not confirmed");
                jedis.srem(manifestKey, uuid);
                jedis.hdel(hashes, uuid);
                removed++;
                obsolete--;
                telemetry.progress(content.size(), synced.size(), obsolete);
            }
            List<Document> batch = new ArrayList<>();
            Map<String, String> batchHashes = new LinkedHashMap<>();
            for (var entry : content.entrySet()) {
                String uuid = entry.getKey(), text = entry.getValue().toString();
                if (!force && synced.contains(uuid))
                    continue;
                if ("AUTO".equals(source) && added + updated + batch.size() >= 20)
                    continue;
                batch.add(Document.builder().id(uuid).text(text).metadata("productId", productIds.get(uuid)).build());
                batchHashes.put(uuid, expected.get(uuid));
                if (batch.size() == 10) {
                    persistBatch(store, jedis, hashes, batch, batchHashes);
                    for (String id : batchHashes.keySet()) {
                        if (existing.contains(id))
                            updated++;
                        else
                            added++;
                        synced.add(id);
                    }
                    batch.clear();
                    batchHashes.clear();
                    telemetry.progress(content.size(), synced.size(), obsolete);
                }
            }
            if (!batch.isEmpty()) {
                persistBatch(store, jedis, hashes, batch, batchHashes);
                for (String id : batchHashes.keySet()) {
                    if (existing.contains(id))
                        updated++;
                    else
                        added++;
                    synced.add(id);
                }
            }
            int indexed = added + updated, pending = content.size() - synced.size();
            telemetry.progress(content.size(), synced.size(), obsolete);
            telemetry.finish(source, started, added, updated, removed, null);
            if (indexed + removed > 0)
                LOG.info("MusicStore vector sync: indexed={}, removed={}, pending={}", indexed, removed, pending);
            return Map.of("indexed", indexed, "removed", removed, "pending", pending, "mode", "redis-vector",
                "message", "Đã đồng bộ Redis Vector Store; giá và tồn kho vẫn lấy từ MariaDB");
        } catch (RuntimeException ex) {
            telemetry.finish(source, started, added, updated, removed, ex.getClass().getSimpleName());
            throw ex;
        } finally {
            syncLock.unlock();
        }
    }

    private void persistBatch(VectorStore store, JedisPooled jedis, String hashes, List<Document> batch, Map<String,
        String> batchHashes) {
        // Track attempted IDs so partial writes can also be removed if a product disappears.
        for (String id : batchHashes.keySet())
            jedis.sadd(manifestKey, id);
        store.add(List.copyOf(batch));
        // Only mark successful writes; retry missing or failed vectors next cycle.
        for (String id : batchHashes.keySet()) {
            if (!jedis.exists(prefix + id))
                throw new IllegalStateException("Vector write not confirmed");
            jedis.hset(hashes, id, batchHashes.get(id));
        }
    }
}
