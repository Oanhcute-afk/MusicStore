package vn.edu.iuh.musicstore.ai;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.redis.RedisVectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import redis.clients.jedis.JedisPooled;

/**
 * Tích hợp Redis Stack (Redis Search + RedisJSON) theo yêu cầu bài học.
 * Chỉ tạo các bean Redis/VectorStore khi profile "semantic" được bật.
 * MariaDB tiếp tục quản lý sản phẩm, giá, tồn kho, đơn hàng và hành vi khách.
 */
@Configuration
@Profile("semantic")
public class SemanticRedisConfig {
    @Bean(destroyMethod = "close")
    public JedisPooled semanticJedis(
            @Value("${app.ai.redis.url:}") String url,
            @Value("${app.ai.redis.host:localhost}") String host,
            @Value("${app.ai.redis.port:6379}") int port,
            @Value("${app.ai.redis.username:}") String username,
            @Value("${app.ai.redis.password:}") String password) {
        if (url != null && !url.isBlank()) {
            return new JedisPooled(url.trim());
        }
        if (password != null && !password.isBlank()) {
            String user = (username == null || username.isBlank()) ? "default" : username.trim();
            return new JedisPooled(host.trim(), port, user, password);
        }
        return new JedisPooled(host.trim(), port);
    }

    @Bean
    public VectorStore musicstoreVectorStore(JedisPooled semanticJedis,
        EmbeddingModel embeddingModel,
    @Value("${app.ai.redis.index-name:musicstore-products-v1}") String indexName,
    @Value("${app.ai.redis.prefix:musicstore:product-vector:}") String prefix) {
        return RedisVectorStore.builder(semanticJedis, embeddingModel)
            .indexName(indexName)
            .prefix(prefix)
            .metadataFields(RedisVectorStore.MetadataField.tag("productId"))
            .vectorAlgorithm(RedisVectorStore.Algorithm.HNSW)
            .initializeSchema(true)
            .build();
    }
}
