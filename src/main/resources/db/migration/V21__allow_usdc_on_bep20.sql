-- USDC can now use BEP20 as well as BASE.
-- A receiving address is unique per currency and network, because USDT and USDC share BEP20.
ALTER TABLE deposit_addresses
    DROP INDEX uk_deposit_addresses_network,
    ADD CONSTRAINT uk_deposit_addresses_currency_network UNIQUE (currency, network),
    DROP CHECK chk_deposit_addresses_currency_network,
    ADD CONSTRAINT chk_deposit_addresses_currency_network
        CHECK (
            (currency = 'USDT' AND network IN ('TRC20', 'BEP20'))
                OR
            (currency = 'USDC' AND network IN ('BASE', 'BEP20'))
            );

ALTER TABLE wallet_external_addresses
    DROP CHECK chk_wallet_external_addresses_currency_network,
    ADD CONSTRAINT chk_wallet_external_addresses_currency_network
        CHECK (
            (currency = 'USDT' AND network IN ('TRC20', 'BEP20'))
                OR
            (currency = 'USDC' AND network IN ('BASE', 'BEP20'))
            );
