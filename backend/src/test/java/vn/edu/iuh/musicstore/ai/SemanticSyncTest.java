package vn.edu.iuh.musicstore.ai;

import org.junit.jupiter.api.Test;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import redis.clients.jedis.JedisPooled;
import vn.edu.iuh.musicstore.repository.*;
import vn.edu.iuh.musicstore.service.CatalogService;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class SemanticSyncTest {
    @Test
    void detectsChangesRetriesAndRemovesObsolete() {
        VectorStore store = mock(VectorStore.class);
        JedisPooled redis = mock(JedisPooled.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        @SuppressWarnings("unchecked") ObjectProvider<VectorStore> provider = mock(ObjectProvider.class);
        @SuppressWarnings("unchecked") ObjectProvider<JedisPooled> jedisProvider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(store);
        when(jedisProvider.getIfAvailable()).thenReturn(redis);
        String id = VectorContent.id("1"), key = "test:" + id, manifest = "manifest", hashKey = manifest + ":content-sha256:v2";
        Set<String> tracked = new HashSet<>(), keys = new HashSet<>();
        Map<String, String> hashes = new HashMap<>();
        when(redis.smembers(manifest)).thenAnswer(inv -> new HashSet<>(tracked));
        when(redis.hgetAll(hashKey)).thenAnswer(inv -> new HashMap<>(hashes));
        when(redis.exists(key)).thenAnswer(inv -> keys.contains(key));
        when(redis.sadd(manifest, id)).thenAnswer(inv -> {
            tracked.add(id);
            return 1L;
        });
        when(redis.srem(manifest, id)).thenAnswer(inv -> {
            tracked.remove(id);
            return 1L;
        });
        when(redis.hset(eq(hashKey), eq(id), anyString())).thenAnswer(inv -> {
            hashes.put(id, inv.getArgument(2));
            return 1L;
        });
        when(redis.hdel(hashKey, id)).thenAnswer(inv -> {
            hashes.remove(id);
            return 1L;
        });
        doAnswer(inv -> {
            keys.add(key);
            return null;
        }).when(store).add(anyList());
        doAnswer(inv -> {
            keys.remove(key);
            return null;
        }).when(store).delete(anyList());
        var row = new HashMap<String, Object>(Map.of("id", 1L, "name", "Piano A", "category", "Piano"));
        when(jdbc.queryForList(anyString())).thenReturn(List.of(row));
        var sync = new SemanticCatalogService(provider, jedisProvider, mock(ProductRepository.class), mock(CategoryRepository.class),
            mock(BrandRepository.class), mock(CatalogService.class), jdbc, "test:", manifest);
        try {
            assertNull(sync.monitoring().counts());
            assertEquals(1, sync.syncChanges().get("indexed"));
            assertEquals(1, sync.monitoring().counts().synced());
            assertEquals(1, sync.monitoring().lastRun().added());
            assertEquals(0, sync.syncChanges().get("indexed"));
            verify(store, times(1)).add(anyList());
            row.put("name", "Piano B");
            String old = hashes.get(id);
            doThrow(new IllegalStateException("mock error")).doAnswer(inv -> {
                keys.add(key);
                return null;
            }).when(store).add(anyList());
            assertThrows(IllegalStateException.class, sync::syncChanges);
            assertEquals(old, hashes.get(id));
            assertEquals("ERROR", sync.monitoring().status());
            assertEquals(1, sync.monitoring().counts().pending());
            assertEquals(1, sync.syncChanges().get("indexed"));
            assertNotEquals(old, hashes.get(id));
            assertEquals(1, sync.monitoring().lastRun().updated());
            keys.clear();
            assertEquals(1, sync.syncChanges().get("indexed"));
            when(jdbc.queryForList(anyString())).thenReturn(List.of());
            assertEquals(1, sync.syncChanges().get("removed"));
            assertTrue(hashes.isEmpty());
            assertTrue(tracked.isEmpty());
            assertEquals(1, sync.monitoring().lastRun().removed());
            assertEquals(0, sync.monitoring().counts().total());
            assertEquals(0, sync.monitoring().counts().obsolete());
        } finally {
            sync.stopSync();
        }
    }
}
