CREATE TABLE companies (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name       VARCHAR(120) NOT NULL,
    subdomain  VARCHAR(30)  NOT NULL,
    created_at DATETIME(6)  NOT NULL,
    CONSTRAINT uk_companies_subdomain UNIQUE (subdomain)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE users (
    id              BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id      BIGINT       NOT NULL,
    full_name       VARCHAR(120) NOT NULL,
    email           VARCHAR(190) NOT NULL,
    phone           VARCHAR(20)  NULL,
    password_hash   VARCHAR(100) NULL,
    role            VARCHAR(30)  NOT NULL,
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    session_version INT          NOT NULL DEFAULT 0,
    created_at      DATETIME(6)  NOT NULL,
    CONSTRAINT uk_users_email UNIQUE (email),
    -- Lets other tables prove that their user is in the same company.
    CONSTRAINT uk_users_company_id UNIQUE (company_id, id),
    CONSTRAINT fk_users_company FOREIGN KEY (company_id) REFERENCES companies (id)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE user_tokens (
    id         BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id BIGINT      NOT NULL,
    user_id    BIGINT      NOT NULL,
    type       VARCHAR(20) NOT NULL,
    token_hash CHAR(64)    NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    used_at    DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_user_tokens_hash UNIQUE (token_hash),
    CONSTRAINT fk_user_tokens_user FOREIGN KEY (company_id, user_id) REFERENCES users (company_id, id),
    INDEX ix_user_tokens_user_type (user_id, type)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
