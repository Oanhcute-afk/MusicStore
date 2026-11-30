package vn.edu.iuh.musicstore.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ensures any product variant without unit_cost is initialized with its selling price (rounded to VND).
 */
@Component
public class VariantUnitCostInitializer implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(VariantUnitCostInitializer.class);

    private final JdbcTemplate db;

    public VariantUnitCostInitializer(JdbcTemplate db) {
        this.db = db;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        int updatedVariants = db.update(
            "UPDATE product_variants SET unit_cost = ROUND(price, 0) WHERE unit_cost IS NULL AND price IS NOT NULL");
        if (updatedVariants > 0) {
            log.info("Initialized missing unit_cost from selling price for {} product variants", updatedVariants);
        }
        int updatedOrderItems = db.update(
            "UPDATE order_items oi JOIN product_variants pv ON pv.id = oi.variant_id "
                + "SET oi.unit_cost_at_sale = pv.unit_cost "
                + "WHERE oi.unit_cost_at_sale IS NULL AND oi.cost_unknown = 0 AND pv.unit_cost IS NOT NULL");
        if (updatedOrderItems > 0) {
            log.info("Backfilled missing unit_cost_at_sale from variant unit_cost for {} order items", updatedOrderItems);
        }
    }
}
