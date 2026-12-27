ALTER TABLE leases ADD COLUMN relist BOOLEAN NOT NULL DEFAULT FALSE COMMENT 'list the unit again when the lease ends';

CREATE TABLE maintenance_requests (
    id          BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id  BIGINT         NOT NULL,
    unit_id     BIGINT         NOT NULL,
    reported_by BIGINT         NOT NULL,
    worker_id   BIGINT         NULL,
    title       VARCHAR(120)   NOT NULL,
    description VARCHAR(2000)  NULL,
    category    VARCHAR(20)    NOT NULL,
    urgency     VARCHAR(20)    NOT NULL,
    status      VARCHAR(20)    NOT NULL,
    cost        DECIMAL(12, 2) NULL,
    created_at  DATETIME(6)    NOT NULL,
    CONSTRAINT uk_maintenance_requests_company_id UNIQUE (company_id, id),
    CONSTRAINT fk_maintenance_requests_unit FOREIGN KEY (company_id, unit_id) REFERENCES units (company_id, id),
    CONSTRAINT fk_maintenance_requests_reporter FOREIGN KEY (company_id, reported_by) REFERENCES users (company_id, id),
    CONSTRAINT fk_maintenance_requests_worker FOREIGN KEY (company_id, worker_id) REFERENCES users (company_id, id),
    INDEX ix_maintenance_requests_status (company_id, status)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE maintenance_photos (
    id         BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id BIGINT      NOT NULL,
    request_id BIGINT      NOT NULL,
    file_id    BIGINT      NOT NULL,
    stage      VARCHAR(20) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_maintenance_photos_file UNIQUE (file_id),
    CONSTRAINT fk_maintenance_photos_request FOREIGN KEY (company_id, request_id) REFERENCES maintenance_requests (company_id, id),
    CONSTRAINT fk_maintenance_photos_file FOREIGN KEY (company_id, file_id) REFERENCES files (company_id, id)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE maintenance_history (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id BIGINT       NOT NULL,
    request_id BIGINT       NOT NULL,
    old_status VARCHAR(20)  NULL COMMENT 'empty for the report itself',
    new_status VARCHAR(20)  NOT NULL,
    changed_by BIGINT       NOT NULL,
    note       VARCHAR(300) NULL,
    created_at DATETIME(6)  NOT NULL,
    CONSTRAINT fk_maintenance_history_request FOREIGN KEY (company_id, request_id) REFERENCES maintenance_requests (company_id, id),
    CONSTRAINT fk_maintenance_history_user FOREIGN KEY (company_id, changed_by) REFERENCES users (company_id, id)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

-- Lets a share point to a line of its own company only.
ALTER TABLE invoice_lines ADD CONSTRAINT uk_invoice_lines_company_id UNIQUE (company_id, id);

CREATE TABLE utility_bills (
    id           BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id   BIGINT         NOT NULL,
    property_id  BIGINT         NOT NULL,
    type         VARCHAR(20)    NOT NULL,
    period       DATE           NOT NULL COMMENT 'first day of the month',
    amount       DECIMAL(12, 2) NOT NULL,
    split_method VARCHAR(20)    NOT NULL,
    created_at   DATETIME(6)    NOT NULL,
    CONSTRAINT uk_utility_bills_company_id UNIQUE (company_id, id),
    CONSTRAINT fk_utility_bills_property FOREIGN KEY (company_id, property_id) REFERENCES properties (company_id, id)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE utility_shares (
    id              BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id      BIGINT         NOT NULL,
    utility_bill_id BIGINT         NOT NULL,
    lease_id        BIGINT         NOT NULL,
    percentage      DECIMAL(5, 2)  NULL,
    amount          DECIMAL(12, 2) NOT NULL,
    invoice_line_id BIGINT         NULL COMMENT 'empty until it is on a bill of the tenant',
    created_at      DATETIME(6)    NOT NULL,
    CONSTRAINT uk_utility_shares_lease UNIQUE (utility_bill_id, lease_id),
    CONSTRAINT uk_utility_shares_line UNIQUE (invoice_line_id),
    CONSTRAINT fk_utility_shares_bill FOREIGN KEY (company_id, utility_bill_id) REFERENCES utility_bills (company_id, id),
    CONSTRAINT fk_utility_shares_lease FOREIGN KEY (company_id, lease_id) REFERENCES leases (company_id, id),
    CONSTRAINT fk_utility_shares_line FOREIGN KEY (company_id, invoice_line_id) REFERENCES invoice_lines (company_id, id)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE notifications (
    id            BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id    BIGINT      NOT NULL,
    user_id       BIGINT      NOT NULL,
    type          VARCHAR(30) NOT NULL,
    reference_id  BIGINT      NOT NULL COMMENT 'the invoice, payment, lease or repair',
    scheduled_for DATETIME(6) NOT NULL,
    status        VARCHAR(20) NOT NULL,
    attempts      INT         NOT NULL DEFAULT 0,
    next_try_at   DATETIME(6) NOT NULL,
    sent_at       DATETIME(6) NULL,
    created_at    DATETIME(6) NOT NULL,
    CONSTRAINT uk_notifications_once UNIQUE (user_id, type, reference_id, scheduled_for),
    CONSTRAINT fk_notifications_user FOREIGN KEY (company_id, user_id) REFERENCES users (company_id, id),
    INDEX ix_notifications_due (status, next_try_at)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
