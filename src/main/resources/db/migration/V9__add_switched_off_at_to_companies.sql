ALTER TABLE companies
    ADD COLUMN switched_off_at DATETIME(6) NULL COMMENT 'empty while the company is on' AFTER subdomain;
