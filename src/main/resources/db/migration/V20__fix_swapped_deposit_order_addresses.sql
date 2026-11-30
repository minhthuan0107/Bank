-- Orders created between 2026-10-18 and this fix stored the two addresses the wrong way round:
-- source_address held our receiving address and destination_address the user's wallet.
-- Only rows that are provably swapped are changed: the "source" is one of our receiving addresses
-- for that currency and network, and the "destination" is not. Correct rows never match.
CREATE TEMPORARY TABLE swapped_deposit_orders AS
SELECT o.id, o.source_address AS ours, o.destination_address AS theirs
FROM deposit_orders o
WHERE o.source_address IS NOT NULL
  AND EXISTS (SELECT 1 FROM deposit_addresses a
              WHERE a.currency = o.currency AND a.network = o.network AND a.address = o.source_address)
  AND NOT EXISTS (SELECT 1 FROM deposit_addresses a
                  WHERE a.currency = o.currency AND a.network = o.network AND a.address = o.destination_address);

UPDATE deposit_orders o
    JOIN swapped_deposit_orders s ON s.id = o.id
SET o.destination_address = s.ours,
    o.source_address      = s.theirs;

DROP TEMPORARY TABLE swapped_deposit_orders;
