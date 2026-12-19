-- A user can now have up to two deposit addresses, one per currency and network.
-- The limit of two is enforced by the application, not by the database.
-- The new key starts with user_id, so it also keeps backing the foreign key
-- once the old one-row-per-user key is dropped.
ALTER TABLE user_deposit_addresses
    ADD CONSTRAINT uk_user_deposit_addresses_user_currency_network
        UNIQUE (user_id, currency, network);

ALTER TABLE user_deposit_addresses
    DROP INDEX uk_user_deposit_addresses_user_id;
