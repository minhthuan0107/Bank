-- Each user gets their own receiving address for deposits, entered by an admin.
-- The old shared deposit_addresses table is no longer read by the application.
CREATE TABLE user_deposit_addresses (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    user_id    BIGINT       NOT NULL,
    currency   VARCHAR(10)  NOT NULL,
    network    VARCHAR(20)  NOT NULL,
    address    VARCHAR(255) NOT NULL,
    created_at DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),
    CONSTRAINT uk_user_deposit_addresses_user_id UNIQUE (user_id),
    CONSTRAINT fk_user_deposit_addresses_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT chk_user_deposit_addresses_currency_network
        CHECK (
            (currency = 'USDT' AND network IN ('TRC20', 'BEP20'))
                OR
            (currency = 'USDC' AND network IN ('BASE', 'BEP20'))
            )
);
