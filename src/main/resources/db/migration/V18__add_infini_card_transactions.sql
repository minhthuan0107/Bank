-- Snapshot of each card's transactions as returned by GET /v2/cards/transactions.
-- Infini returns no transaction ID there, so a sync replaces all rows of a card.
CREATE TABLE infini_card_transactions (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    card_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    type VARCHAR(30) NOT NULL,
    status VARCHAR(30) NOT NULL,
    amount DECIMAL(19,4) NOT NULL,
    fee DECIMAL(19,4) NULL,
    currency VARCHAR(10) NULL,
    merchant VARCHAR(255) NULL,
    transaction_amount DECIMAL(19,4) NULL,
    transaction_currency VARCHAR(10) NULL,
    transaction_time DATETIME(6) NULL,
    settled_at DATETIME(6) NULL,
    synced_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_infini_tx_card FOREIGN KEY (card_id) REFERENCES cards_infini(id),
    INDEX idx_infini_tx_user_time (user_id, transaction_time),
    INDEX idx_infini_tx_card (card_id)
);

ALTER TABLE cards_infini ADD COLUMN synced_at DATETIME(6) NULL;

-- Audit of every change a balance sync made to a card and its owner's wallet.
CREATE TABLE infini_balance_adjustments (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    card_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    card_status VARCHAR(20) NOT NULL,
    previous_balance DECIMAL(19,4) NOT NULL,
    provider_balance DECIMAL(19,4) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    INDEX idx_infini_adjustment_card (card_id, created_at)
);
