-- Every manual decision an admin takes on an Infini order held for review.
CREATE TABLE infini_order_resolutions (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    order_kind VARCHAR(10) NOT NULL,
    request_id VARCHAR(36) NOT NULL,
    admin_id BIGINT NOT NULL,
    decision VARCHAR(10) NOT NULL,
    note VARCHAR(500) NOT NULL,
    previous_reason VARCHAR(100) NULL,
    provider_tx_id VARCHAR(100) NULL,
    created_at DATETIME(6) NOT NULL,
    INDEX idx_infini_resolution_request (request_id)
);
