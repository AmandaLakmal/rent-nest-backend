ALTER TABLE leases
    ADD COLUMN deposit_received_on DATE NULL COMMENT 'empty until the landlord has the deposit' AFTER deposit,
    ADD COLUMN deposit_method VARCHAR(20) NULL COMMENT 'CASH or BANK_TRANSFER' AFTER deposit_received_on;
