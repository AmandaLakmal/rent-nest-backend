CREATE TABLE leases (
    id                 BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id         BIGINT         NOT NULL,
    unit_id            BIGINT         NOT NULL,
    tenant_id          BIGINT         NOT NULL,
    start_date         DATE           NOT NULL,
    end_date           DATE           NOT NULL COMMENT 'last day of the lease',
    rent               DECIMAL(12, 2) NOT NULL,
    deposit            DECIMAL(12, 2) NOT NULL,
    due_day            INT            NOT NULL,
    late_fee           DECIMAL(12, 2) NOT NULL,
    late_grace_days    INT            NOT NULL,
    occupants          INT            NOT NULL,
    status             VARCHAR(20)    NOT NULL,
    termination_reason VARCHAR(300)   NULL COMMENT 'set when the lease is ended early',
    renewed_from_id    BIGINT         NULL,
    created_at         DATETIME(6)    NOT NULL,
    CONSTRAINT uk_leases_company_id UNIQUE (company_id, id),
    CONSTRAINT fk_leases_unit FOREIGN KEY (company_id, unit_id) REFERENCES units (company_id, id),
    CONSTRAINT fk_leases_tenant FOREIGN KEY (company_id, tenant_id) REFERENCES users (company_id, id),
    CONSTRAINT fk_leases_renewed_from FOREIGN KEY (company_id, renewed_from_id) REFERENCES leases (company_id, id),
    INDEX ix_leases_unit_status (unit_id, status),
    INDEX ix_leases_status_end (status, end_date)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE lease_clauses (
    id            BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id    BIGINT        NOT NULL,
    lease_id      BIGINT        NOT NULL,
    clause_number INT           NOT NULL,
    text          VARCHAR(2000) NOT NULL,
    created_at    DATETIME(6)   NOT NULL,
    CONSTRAINT uk_lease_clauses UNIQUE (lease_id, clause_number),
    CONSTRAINT fk_lease_clauses_lease FOREIGN KEY (company_id, lease_id) REFERENCES leases (company_id, id)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE inspections (
    id              BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id      BIGINT        NOT NULL,
    lease_id        BIGINT        NOT NULL,
    type            VARCHAR(20)   NOT NULL,
    acknowledged_at DATETIME(6)   NULL,
    tenant_comment  VARCHAR(1000) NULL,
    created_by      BIGINT        NOT NULL,
    created_at      DATETIME(6)   NOT NULL,
    CONSTRAINT uk_inspections_lease_type UNIQUE (lease_id, type),
    CONSTRAINT uk_inspections_company_id UNIQUE (company_id, id),
    CONSTRAINT fk_inspections_lease FOREIGN KEY (company_id, lease_id) REFERENCES leases (company_id, id),
    CONSTRAINT fk_inspections_user FOREIGN KEY (company_id, created_by) REFERENCES users (company_id, id)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE inspection_items (
    id             BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id     BIGINT        NOT NULL,
    inspection_id  BIGINT        NOT NULL,
    room           VARCHAR(80)   NOT NULL,
    condition_note VARCHAR(1000) NOT NULL,
    sort_order     INT           NOT NULL,
    created_at     DATETIME(6)   NOT NULL,
    CONSTRAINT uk_inspection_items_company_id UNIQUE (company_id, id),
    CONSTRAINT fk_inspection_items FOREIGN KEY (company_id, inspection_id) REFERENCES inspections (company_id, id)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE inspection_photos (
    id         BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id BIGINT      NOT NULL,
    item_id    BIGINT      NOT NULL,
    file_id    BIGINT      NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_inspection_photos_file UNIQUE (file_id),
    CONSTRAINT fk_inspection_photos_item FOREIGN KEY (company_id, item_id) REFERENCES inspection_items (company_id, id),
    CONSTRAINT fk_inspection_photos_file FOREIGN KEY (company_id, file_id) REFERENCES files (company_id, id)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE deposit_deductions (
    id         BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id BIGINT         NOT NULL,
    lease_id   BIGINT         NOT NULL,
    amount     DECIMAL(12, 2) NOT NULL,
    reason     VARCHAR(200)   NOT NULL,
    file_id    BIGINT         NULL COMMENT 'photo that proves the damage',
    created_by BIGINT         NOT NULL,
    created_at DATETIME(6)    NOT NULL,
    CONSTRAINT uk_deposit_deductions_file UNIQUE (file_id),
    CONSTRAINT fk_deposit_deductions_lease FOREIGN KEY (company_id, lease_id) REFERENCES leases (company_id, id),
    CONSTRAINT fk_deposit_deductions_file FOREIGN KEY (company_id, file_id) REFERENCES files (company_id, id),
    CONSTRAINT fk_deposit_deductions_user FOREIGN KEY (company_id, created_by) REFERENCES users (company_id, id)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
