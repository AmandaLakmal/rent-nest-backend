ALTER TABLE leases ADD COLUMN billing_from DATE NULL COMMENT 'first month that is billed, set at activation';
-- Leases that are already active are billed from this month.
UPDATE leases SET billing_from = DATE_FORMAT(CURRENT_DATE, '%Y-%m-01') WHERE status = 'ACTIVE';

CREATE TABLE invoices (
    id         BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id BIGINT      NOT NULL,
    lease_id   BIGINT      NOT NULL,
    period     DATE        NOT NULL COMMENT 'first day of the month',
    due_date   DATE        NOT NULL,
    status     VARCHAR(20) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_invoices_lease_period UNIQUE (lease_id, period),
    CONSTRAINT uk_invoices_company_id UNIQUE (company_id, id),
    CONSTRAINT fk_invoices_lease FOREIGN KEY (company_id, lease_id) REFERENCES leases (company_id, id),
    INDEX ix_invoices_status_due (status, due_date)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE invoice_lines (
    id          BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id  BIGINT         NOT NULL,
    invoice_id  BIGINT         NOT NULL,
    type        VARCHAR(20)    NOT NULL,
    description VARCHAR(200)   NOT NULL,
    amount      DECIMAL(12, 2) NOT NULL,
    created_at  DATETIME(6)    NOT NULL,
    -- One rent line and one late fee for each invoice. Utility lines can repeat.
    single_type VARCHAR(20) GENERATED ALWAYS AS (CASE WHEN type = 'UTILITY' THEN NULL ELSE type END) STORED,
    CONSTRAINT uk_invoice_lines_single UNIQUE (invoice_id, single_type),
    CONSTRAINT fk_invoice_lines_invoice FOREIGN KEY (company_id, invoice_id) REFERENCES invoices (company_id, id)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE payments (
    id                  BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id          BIGINT         NOT NULL,
    invoice_id          BIGINT         NOT NULL,
    amount              DECIMAL(12, 2) NOT NULL,
    method              VARCHAR(20)    NOT NULL,
    status              VARCHAR(20)    NOT NULL,
    paid_on             DATE           NULL COMMENT 'empty until an online payment is finished',
    slip_file_id        BIGINT         NULL,
    provider_reference  VARCHAR(60)    NULL COMMENT 'our order number at PayHere',
    provider_payment_id VARCHAR(60)    NULL,
    reviewed_by         BIGINT         NULL,
    reviewed_at         DATETIME(6)    NULL,
    rejection_reason    VARCHAR(300)   NULL,
    created_at          DATETIME(6)    NOT NULL,
    CONSTRAINT uk_payments_slip UNIQUE (slip_file_id),
    CONSTRAINT uk_payments_reference UNIQUE (provider_reference),
    CONSTRAINT fk_payments_invoice FOREIGN KEY (company_id, invoice_id) REFERENCES invoices (company_id, id),
    CONSTRAINT fk_payments_file FOREIGN KEY (company_id, slip_file_id) REFERENCES files (company_id, id),
    CONSTRAINT fk_payments_reviewer FOREIGN KEY (company_id, reviewed_by) REFERENCES users (company_id, id),
    INDEX ix_payments_company_status (company_id, status, created_at)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
