-- Every foreign key includes company_id, so MySQL itself refuses to join two companies' records.
CREATE TABLE properties (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id  BIGINT       NOT NULL,
    landlord_id BIGINT       NOT NULL,
    name        VARCHAR(120) NOT NULL,
    address     VARCHAR(255) NOT NULL,
    area        VARCHAR(60)  NOT NULL,
    archived    BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at  DATETIME(6)  NOT NULL,
    CONSTRAINT uk_properties_company_id UNIQUE (company_id, id),
    CONSTRAINT fk_properties_landlord FOREIGN KEY (company_id, landlord_id) REFERENCES users (company_id, id),
    INDEX ix_properties_area (area)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE property_managers (
    id          BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id  BIGINT      NOT NULL,
    property_id BIGINT      NOT NULL,
    user_id     BIGINT      NOT NULL,
    created_at  DATETIME(6) NOT NULL,
    CONSTRAINT uk_property_managers UNIQUE (property_id, user_id),
    CONSTRAINT fk_property_managers_property FOREIGN KEY (company_id, property_id) REFERENCES properties (company_id, id),
    CONSTRAINT fk_property_managers_user FOREIGN KEY (company_id, user_id) REFERENCES users (company_id, id)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE units (
    id            BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id    BIGINT         NOT NULL,
    property_id   BIGINT         NOT NULL,
    name          VARCHAR(80)    NOT NULL,
    type          VARCHAR(20)    NOT NULL,
    bedrooms      INT            NOT NULL,
    bathrooms     INT            NOT NULL,
    floor_area    INT            NULL COMMENT 'square feet',
    monthly_rent  DECIMAL(12, 2) NOT NULL,
    status        VARCHAR(20)    NOT NULL,
    listing_title VARCHAR(120)   NULL,
    description   VARCHAR(2000)  NULL COMMENT 'shown to the public',
    archived      BOOLEAN        NOT NULL DEFAULT FALSE,
    created_at    DATETIME(6)    NOT NULL,
    CONSTRAINT uk_units_company_id UNIQUE (company_id, id),
    CONSTRAINT fk_units_property FOREIGN KEY (company_id, property_id) REFERENCES properties (company_id, id),
    INDEX ix_units_public (status, archived, type, monthly_rent)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE files (
    id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id    BIGINT       NOT NULL,
    storage_key   VARCHAR(100) NOT NULL,
    original_name VARCHAR(200) NOT NULL,
    content_type  VARCHAR(50)  NOT NULL,
    size          BIGINT       NOT NULL,
    uploaded_by   BIGINT       NOT NULL,
    created_at    DATETIME(6)  NOT NULL,
    CONSTRAINT uk_files_storage_key UNIQUE (storage_key),
    CONSTRAINT uk_files_company_id UNIQUE (company_id, id),
    CONSTRAINT fk_files_user FOREIGN KEY (company_id, uploaded_by) REFERENCES users (company_id, id)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE unit_photos (
    id         BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id BIGINT      NOT NULL,
    unit_id    BIGINT      NOT NULL,
    file_id    BIGINT      NOT NULL,
    sort_order INT         NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_unit_photos_file UNIQUE (file_id),
    CONSTRAINT fk_unit_photos_unit FOREIGN KEY (company_id, unit_id) REFERENCES units (company_id, id),
    CONSTRAINT fk_unit_photos_file FOREIGN KEY (company_id, file_id) REFERENCES files (company_id, id)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE enquiries (
    id         BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id BIGINT        NOT NULL,
    unit_id    BIGINT        NOT NULL,
    name       VARCHAR(120)  NOT NULL,
    phone      VARCHAR(20)   NULL,
    email      VARCHAR(190)  NULL,
    message    VARCHAR(1000) NOT NULL,
    status     VARCHAR(20)   NOT NULL,
    created_at DATETIME(6)   NOT NULL,
    CONSTRAINT fk_enquiries_unit FOREIGN KEY (company_id, unit_id) REFERENCES units (company_id, id),
    INDEX ix_enquiries_company_status (company_id, status, created_at)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE audit_logs (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id  BIGINT       NOT NULL,
    user_id     BIGINT       NOT NULL,
    property_id BIGINT       NULL COMMENT 'limits what a landlord can see',
    action      VARCHAR(40)  NOT NULL,
    entity_type VARCHAR(40)  NOT NULL,
    entity_id   BIGINT       NOT NULL,
    entity_name VARCHAR(255) NOT NULL COMMENT 'name at that moment',
    old_value   VARCHAR(500) NULL,
    new_value   VARCHAR(500) NULL,
    created_at  DATETIME(6)  NOT NULL,
    CONSTRAINT fk_audit_logs_user FOREIGN KEY (company_id, user_id) REFERENCES users (company_id, id),
    CONSTRAINT fk_audit_logs_property FOREIGN KEY (company_id, property_id) REFERENCES properties (company_id, id),
    INDEX ix_audit_logs_company_time (company_id, created_at)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE user_tours (
    id           BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id   BIGINT      NOT NULL,
    user_id      BIGINT      NOT NULL,
    tour_key     VARCHAR(40) NOT NULL,
    completed_at DATETIME(6) NOT NULL,
    created_at   DATETIME(6) NOT NULL,
    CONSTRAINT uk_user_tours UNIQUE (user_id, tour_key),
    CONSTRAINT fk_user_tours_user FOREIGN KEY (company_id, user_id) REFERENCES users (company_id, id)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
