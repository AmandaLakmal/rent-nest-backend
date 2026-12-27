CREATE TABLE repair_suggestions (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id BIGINT       NOT NULL,
    request_id BIGINT       NOT NULL,
    category   VARCHAR(20)  NOT NULL,
    urgency    VARCHAR(20)  NOT NULL,
    summary    VARCHAR(300) NOT NULL,
    question   VARCHAR(300) NULL COMMENT 'empty when the report is clear',
    answer     VARCHAR(500) NULL,
    created_at DATETIME(6)  NOT NULL,
    CONSTRAINT uk_repair_suggestions_request UNIQUE (company_id, request_id),
    CONSTRAINT fk_repair_suggestions_request FOREIGN KEY (company_id, request_id) REFERENCES maintenance_requests (company_id, id)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE TABLE ai_usage (
    id         BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id BIGINT      NOT NULL,
    user_id    BIGINT      NOT NULL,
    feature    VARCHAR(20) NOT NULL,
    used_on    DATE        NOT NULL COMMENT 'the day in Sri Lanka',
    calls      INT         NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_ai_usage_day UNIQUE (user_id, feature, used_on),
    CONSTRAINT fk_ai_usage_user FOREIGN KEY (company_id, user_id) REFERENCES users (company_id, id)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
