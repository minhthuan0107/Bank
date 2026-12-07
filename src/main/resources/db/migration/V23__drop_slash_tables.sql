-- Slash is no longer used. Removes its tables and all their data.
-- Back up the database before this runs: it cannot be undone.
--   cards                      Slash cards (Infini cards live in cards_infini)
--   card_bins, card_holders    Slash card setup
--   card_funding_transactions  Slash card top-ups and withdrawals
--   card_transactions          Slash card payments (Infini uses infini_card_transactions)
--   slash_webhook_events       Slash webhooks

-- These tables were created before Flyway, so drop whatever foreign keys still point at them
-- from other tables before dropping the tables themselves.
DROP PROCEDURE IF EXISTS drop_foreign_keys_to_slash_tables;

DELIMITER //
CREATE PROCEDURE drop_foreign_keys_to_slash_tables()
BEGIN
    DECLARE done INT DEFAULT 0;
    DECLARE owner_table VARCHAR(64);
    DECLARE constraint_name_value VARCHAR(64);
    DECLARE fks CURSOR FOR
        SELECT TABLE_NAME, CONSTRAINT_NAME
        FROM information_schema.REFERENTIAL_CONSTRAINTS
        WHERE CONSTRAINT_SCHEMA = DATABASE()
          AND REFERENCED_TABLE_NAME IN ('cards', 'card_bins', 'card_holders',
                                        'card_funding_transactions', 'card_transactions', 'slash_webhook_events')
          AND TABLE_NAME NOT IN ('cards', 'card_bins', 'card_holders',
                                 'card_funding_transactions', 'card_transactions', 'slash_webhook_events');
    DECLARE CONTINUE HANDLER FOR NOT FOUND SET done = 1;

    OPEN fks;
    drop_loop: LOOP
        FETCH fks INTO owner_table, constraint_name_value;
        IF done = 1 THEN
            LEAVE drop_loop;
        END IF;
        SET @drop_fk_sql = CONCAT('ALTER TABLE `', owner_table, '` DROP FOREIGN KEY `', constraint_name_value, '`');
        PREPARE drop_fk_stmt FROM @drop_fk_sql;
        EXECUTE drop_fk_stmt;
        DEALLOCATE PREPARE drop_fk_stmt;
    END LOOP;
    CLOSE fks;
END //
DELIMITER ;

CALL drop_foreign_keys_to_slash_tables();
DROP PROCEDURE drop_foreign_keys_to_slash_tables;

-- Children first, so the foreign keys between these tables do not block the drops.
DROP TABLE IF EXISTS card_transactions;
DROP TABLE IF EXISTS card_funding_transactions;
DROP TABLE IF EXISTS slash_webhook_events;
DROP TABLE IF EXISTS cards;
DROP TABLE IF EXISTS card_holders;
DROP TABLE IF EXISTS card_bins;
