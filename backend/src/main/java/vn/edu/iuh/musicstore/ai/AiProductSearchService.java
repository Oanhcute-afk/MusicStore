package vn.edu.iuh.musicstore.ai;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Fast authoritative catalog retrieval. Promo price is calculated, never written to products. */
@Service
public class AiProductSearchService {
    private final JdbcTemplate jdbc;
    public AiProductSearchService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }
    // Same promotion rules and two-decimal rounding as CatalogService.effectivePrice().
    private static final String ACTIVE_PRODUCTS = """
        SELECT p.id, p.name, p.category_id AS categoryId, p.brand_id AS brandId, b.name AS brandName,
               p.main_image_url AS image, p.description, p.material, p.origin, p.skill_level AS skillLevel,p.instrument_type AS instrumentType,p.output_ports AS outputPorts,
               MIN(GREATEST(0, v.price -
                   CASE WHEN promo.id IS NOT NULL AND promo.is_active = 1
                                  AND CURRENT_TIMESTAMP(6) BETWEEN promo.start_at AND promo.end_at
                        THEN CASE WHEN promo.discount_type = 'PERCENT'
                                  THEN ROUND(v.price * promo.discount_value / 100, 2)
                                  ELSE promo.discount_value END
                        ELSE 0 END)) AS price,
               SUM(v.stock_quantity) AS stock
          FROM products p
          JOIN categories c ON c.id=p.category_id AND c.is_active=1
          LEFT JOIN brands b ON b.id=p.brand_id
          JOIN product_variants v ON v.product_id = p.id AND v.is_active = 1 AND v.stock_quantity > 0
          LEFT JOIN promotions promo ON promo.id = p.promotion_id
         WHERE p.is_active = 1 AND (p.brand_id IS NULL OR b.is_active=1)
         GROUP BY p.id, p.name, p.category_id, p.brand_id, b.name, p.main_image_url,
                  p.description, p.material, p.origin, p.skill_level,p.instrument_type,p.output_ports
         ORDER BY price ASC, p.id ASC
         LIMIT 2000
        """;
    public List<Map<String, Object>> find(AiPriceConstraint price, String question) {
        return find(price, AiNeedProfile.parse(question));
    }

    public List<Map<String, Object>> find(AiPriceConstraint price, AiNeedProfile need) {
        AiRequestTrace.catalog();
        List<Map<String, Object>> eligible = new ArrayList<>();
        for (Map<String, Object> row : jdbc.queryForList(ACTIVE_PRODUCTS)) {
            // Defensive check in addition to the SQL WHERE clause.
            if (!(row.get("stock") instanceof Number stock) || stock.longValue() <= 0)
                continue;
            if (price.specified() && !price.matches(row.get("price")))
                continue;
            if (!need.eligible(row))
                continue;
            Map<String, Object> item = toItem(row);
            eligible.add(item);
        }
        return eligible;
    }

    public Map<String, Object> byId(Long id) {
        if (id == null)
            return null;
        AiRequestTrace.catalog();
        // Do not apply the generic instrument-only filter here: accessory/audio
        // products selected explicitly must remain available for order preview.
        for (Map<String, Object> row : jdbc.queryForList(ACTIVE_PRODUCTS.replace("GROUP BY p.id", "AND p.id=? GROUP BY p.id"),
            id)) {
            if (((Number) row.get("id")).longValue() == id
                && row.get("stock") instanceof Number stock && stock.longValue() > 0)
                return toItem(row);
        }
        return null;
    }
    /** Real variant/price pairs; a bundle must never quote a price belonging to a different variant. */
    public List<Map<String, Object>> bundleVariants() {
        AiRequestTrace.catalog();
        return jdbc.queryForList("""
            SELECT p.id,p.name,p.category_id AS categoryId,p.brand_id AS brandId,b.name AS brandName,
                   p.main_image_url AS image,p.description,p.skill_level AS skillLevel,p.instrument_type AS instrumentType,p.input_ports AS inputPorts,p.output_ports AS outputPorts,p.string_spec AS stringSpec,p.mic_type AS micType,p.phantom_power AS phantomPower,
                   v.id AS variantId,v.variant_name AS variantName,v.stock_quantity AS stock,
                   GREATEST(0,v.price-CASE WHEN promo.id IS NOT NULL AND promo.is_active=1
                     AND CURRENT_TIMESTAMP(6) BETWEEN promo.start_at AND promo.end_at
                     THEN CASE WHEN promo.discount_type='PERCENT' THEN ROUND(v.price*promo.discount_value/100,2)
                               ELSE promo.discount_value END ELSE 0 END) AS price
            FROM products p JOIN categories c ON c.id=p.category_id AND c.is_active=1
            LEFT JOIN brands b ON b.id=p.brand_id
            JOIN product_variants v ON v.product_id=p.id AND v.is_active=1 AND v.stock_quantity>0
            LEFT JOIN promotions promo ON promo.id=p.promotion_id
            WHERE p.is_active=1 AND (p.brand_id IS NULL OR b.is_active=1)
            ORDER BY price,v.id
            """);
    }

    private static Map<String, Object> toItem(Map<String, Object> row) {
        Map<String, Object> item = new LinkedHashMap<>();
        for (String key : List.of("id", "name", "categoryId", "brandId", "brandName", "image", "price", "stock",
            "description", "material", "origin", "skillLevel", "instrumentType", "outputPorts"))
            item.put(key, row.get(key));
        return item;
    }
}
