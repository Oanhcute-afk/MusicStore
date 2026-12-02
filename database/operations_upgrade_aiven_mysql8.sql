-- MusicStore operations upgrade, additive migration for Aiven MySQL 8.
-- Select your Aiven database (e.g. defaultdb or musicstoredb_v2) in HeidiSQL before running.
-- Safe to rerun multiple times without deleting existing application data.

DELIMITER $$

DROP PROCEDURE IF EXISTS _ms_add_col $$
CREATE PROCEDURE _ms_add_col(
  IN p_table VARCHAR(64),
  IN p_col   VARCHAR(64),
  IN p_def   VARCHAR(255)
)
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = p_table
      AND COLUMN_NAME = p_col
  ) THEN
    SET @sql = CONCAT('ALTER TABLE `', p_table, '` ADD COLUMN `', p_col, '` ', p_def);
    PREPARE stmt FROM @sql;
    EXECUTE stmt;
    DEALLOCATE PREPARE stmt;
  END IF;
END $$

DROP PROCEDURE IF EXISTS _ms_add_idx $$
CREATE PROCEDURE _ms_add_idx(
  IN p_table VARCHAR(64),
  IN p_idx   VARCHAR(64),
  IN p_cols  VARCHAR(255)
)
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = p_table
      AND INDEX_NAME = p_idx
  ) THEN
    SET @sql = CONCAT('CREATE INDEX `', p_idx, '` ON `', p_table, '` (', p_cols, ')');
    PREPARE stmt FROM @sql;
    EXECUTE stmt;
    DEALLOCATE PREPARE stmt;
  END IF;
END $$

DELIMITER ;

-- 1. customer_notifications
CALL _ms_add_col('customer_notifications', 'target_tab', 'VARCHAR(30) NULL');
CALL _ms_add_col('customer_notifications', 'target_id',  'BIGINT NULL');

-- 2. orders
CALL _ms_add_col('orders', 'processing_staff_id',      'BIGINT NULL');
CALL _ms_add_col('orders', 'delivery_window',          'VARCHAR(20) NULL');
CALL _ms_add_col('orders', 'delivery_late_notified',   'BOOLEAN NOT NULL DEFAULT FALSE');
CALL _ms_add_col('orders', 'loyalty_bonus_percent',    'INT NULL');
CALL _ms_add_col('orders', 'loyalty_tier',             'VARCHAR(20) NULL');
CALL _ms_add_col('orders', 'loyalty_shipping_discount','DECIMAL(15,2) NULL');
CALL _ms_add_idx('orders', 'idx_order_processing_staff', 'processing_staff_id, status');

-- 3. order_assignment_history
CREATE TABLE IF NOT EXISTS order_assignment_history (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  order_id BIGINT NOT NULL,
  previous_staff_id BIGINT NULL,
  staff_id BIGINT NULL,
  actor_id BIGINT NOT NULL,
  reason VARCHAR(400) NOT NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  INDEX idx_assignment_order(order_id, id),
  FOREIGN KEY(order_id) REFERENCES orders(id),
  FOREIGN KEY(previous_staff_id) REFERENCES users(id),
  FOREIGN KEY(staff_id) REFERENCES users(id),
  FOREIGN KEY(actor_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4. shipments
CALL _ms_add_col('shipments', 'delay_reason',   'VARCHAR(400) NULL');
CALL _ms_add_col('shipments', 'delay_notified', 'BOOLEAN NOT NULL DEFAULT FALSE');

-- 5. support_conversations & chat_messages
CALL _ms_add_col('support_conversations', 'staff_typing_until',    'DATETIME(6) NULL');
CALL _ms_add_col('support_conversations', 'customer_typing_until', 'DATETIME(6) NULL');
CALL _ms_add_col('support_conversations', 'notified_round',        'BIGINT NOT NULL DEFAULT 0');

CALL _ms_add_col('chat_messages', 'has_image', 'BOOLEAN NOT NULL DEFAULT FALSE');
CALL _ms_add_idx('chat_messages', 'idx_chat_customer_round_page', 'customer_id, round_no, id');

-- 6. support_transfer_history
CREATE TABLE IF NOT EXISTS support_transfer_history (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  customer_id BIGINT NOT NULL,
  round_no BIGINT NOT NULL,
  previous_staff_id BIGINT NOT NULL,
  staff_id BIGINT NULL,
  actor_id BIGINT NOT NULL,
  reason VARCHAR(400) NOT NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  INDEX idx_transfer_customer(customer_id, round_no, id),
  FOREIGN KEY(customer_id) REFERENCES users(id),
  FOREIGN KEY(previous_staff_id) REFERENCES users(id),
  FOREIGN KEY(staff_id) REFERENCES users(id),
  FOREIGN KEY(actor_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 7. support_round_resolutions
CREATE TABLE IF NOT EXISTS support_round_resolutions (
  customer_id BIGINT NOT NULL,
  round_no BIGINT NOT NULL,
  staff_id BIGINT NOT NULL,
  resolved_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  stars TINYINT NULL,
  comment VARCHAR(1000) NULL,
  rated_at DATETIME(6) NULL,
  PRIMARY KEY(customer_id, round_no),
  FOREIGN KEY(customer_id) REFERENCES users(id),
  FOREIGN KEY(staff_id) REFERENCES users(id),
  CHECK(stars IS NULL OR stars BETWEEN 1 AND 5)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 8. support_message_images
CREATE TABLE IF NOT EXISTS support_message_images (
  message_id BIGINT PRIMARY KEY,
  image_bytes MEDIUMBLOB NOT NULL,
  FOREIGN KEY(message_id) REFERENCES chat_messages(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 9. loyalty_rewards
CALL _ms_add_col('loyalty_rewards', 'minimum_tier', 'TINYINT NOT NULL DEFAULT 0');

-- Clean up temporary helper procedures
DROP PROCEDURE IF EXISTS _ms_add_col;
DROP PROCEDURE IF EXISTS _ms_add_idx;

-- 10. Optional demo rewards (disabled initially)
INSERT INTO coupons(code, description, discount_type, discount_value, min_order_amount, start_at, end_at, is_active)
SELECT 'MSTIER_SILVER_2026', 'MusicStore tier reward Silver (operations upgrade)', 'FIXED', 50000, 500000, CURRENT_TIMESTAMP, '2030-12-31 23:59:59', 1
FROM DUAL
WHERE NOT EXISTS(SELECT 1 FROM coupons WHERE code = 'MSTIER_SILVER_2026');

INSERT IGNORE INTO loyalty_rewards(coupon_id, points_cost, is_active, minimum_tier)
SELECT id, 25, 0, 1 FROM coupons
WHERE code = 'MSTIER_SILVER_2026' AND description = 'MusicStore tier reward Silver (operations upgrade)';

INSERT INTO coupons(code, description, discount_type, discount_value, min_order_amount, start_at, end_at, is_active)
SELECT 'MSTIER_GOLD_2026', 'MusicStore tier reward Gold (operations upgrade)', 'FIXED', 200000, 2000000, CURRENT_TIMESTAMP, '2030-12-31 23:59:59', 1
FROM DUAL
WHERE NOT EXISTS(SELECT 1 FROM coupons WHERE code = 'MSTIER_GOLD_2026');

INSERT IGNORE INTO loyalty_rewards(coupon_id, points_cost, is_active, minimum_tier)
SELECT id, 100, 0, 2 FROM coupons
WHERE code = 'MSTIER_GOLD_2026' AND description = 'MusicStore tier reward Gold (operations upgrade)';

INSERT INTO coupons(code, description, discount_type, discount_value, min_order_amount, start_at, end_at, is_active)
SELECT 'MSTIER_PLATINUM_2026', 'MusicStore tier reward Platinum (operations upgrade)', 'FIXED', 500000, 5000000, CURRENT_TIMESTAMP, '2030-12-31 23:59:59', 1
FROM DUAL
WHERE NOT EXISTS(SELECT 1 FROM coupons WHERE code = 'MSTIER_PLATINUM_2026');

INSERT IGNORE INTO loyalty_rewards(coupon_id, points_cost, is_active, minimum_tier)
SELECT id, 250, 0, 3 FROM coupons
WHERE code = 'MSTIER_PLATINUM_2026' AND description = 'MusicStore tier reward Platinum (operations upgrade)';

-- 11. Verification
SELECT DATABASE() AS selected_schema;
SHOW COLUMNS FROM orders LIKE 'processing_staff_id';
SHOW COLUMNS FROM chat_messages LIKE 'has_image';
SHOW COLUMNS FROM loyalty_rewards LIKE 'minimum_tier';
SHOW TABLES LIKE 'support_round_resolutions';
SHOW TABLES LIKE 'order_assignment_history';
