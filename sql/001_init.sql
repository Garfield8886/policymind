CREATE DATABASE IF NOT EXISTS policymind DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE policymind;

CREATE TABLE source (
    id BIGINT UNSIGNED PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(200) NOT NULL,
    base_url VARCHAR(2048) NOT NULL,
    search_domain VARCHAR(255) NULL,
    source_type VARCHAR(32) NOT NULL DEFAULT 'WEBSITE',
    enabled TINYINT(1) NOT NULL DEFAULT 1,
    config_json JSON NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_source_base_url (base_url(255)),
    KEY idx_source_enabled (enabled)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE keyword (
    id BIGINT UNSIGNED PRIMARY KEY AUTO_INCREMENT,
    phrase VARCHAR(300) NOT NULL,
    enabled TINYINT(1) NOT NULL DEFAULT 1,
    tags_json JSON NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_keyword_phrase (phrase),
    KEY idx_keyword_enabled (enabled)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE task (
    id BIGINT UNSIGNED PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(200) NOT NULL,
    enabled TINYINT(1) NOT NULL DEFAULT 1,
    schedule_type VARCHAR(24) NOT NULL DEFAULT 'CRON',
    cron_expression VARCHAR(100) NOT NULL COMMENT 'Six-field cron, interpreted as Asia/Shanghai',
    timezone VARCHAR(64) NOT NULL DEFAULT 'Asia/Shanghai',
    result_limit INT NOT NULL DEFAULT 10,
    classification_rules_json JSON NULL,
    notification_config_json JSON NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_task_enabled (enabled)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE task_source (
    task_id BIGINT UNSIGNED NOT NULL,
    source_id BIGINT UNSIGNED NOT NULL,
    PRIMARY KEY (task_id, source_id),
    CONSTRAINT fk_task_source_task FOREIGN KEY (task_id) REFERENCES task(id) ON DELETE CASCADE,
    CONSTRAINT fk_task_source_source FOREIGN KEY (source_id) REFERENCES source(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE task_keyword (
    task_id BIGINT UNSIGNED NOT NULL,
    keyword_id BIGINT UNSIGNED NOT NULL,
    PRIMARY KEY (task_id, keyword_id),
    CONSTRAINT fk_task_keyword_task FOREIGN KEY (task_id) REFERENCES task(id) ON DELETE CASCADE,
    CONSTRAINT fk_task_keyword_keyword FOREIGN KEY (keyword_id) REFERENCES keyword(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE task_run (
    id BIGINT UNSIGNED PRIMARY KEY AUTO_INCREMENT,
    task_id BIGINT UNSIGNED NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'RUNNING',
    started_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    finished_at DATETIME NULL,
    discovered_count INT NOT NULL DEFAULT 0,
    inserted_count INT NOT NULL DEFAULT 0,
    duplicate_count INT NOT NULL DEFAULT 0,
    error_message TEXT NULL,
    CONSTRAINT fk_task_run_task FOREIGN KEY (task_id) REFERENCES task(id) ON DELETE CASCADE,
    KEY idx_task_run_task_started (task_id, started_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE article (
    id BIGINT UNSIGNED PRIMARY KEY AUTO_INCREMENT,
    source_id BIGINT UNSIGNED NULL,
    canonical_url VARCHAR(2048) NOT NULL,
    url_hash CHAR(64) NOT NULL,
    content_hash CHAR(64) NULL,
    title VARCHAR(1000) NULL,
    author VARCHAR(255) NULL,
    published_at DATETIME NULL,
    captured_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    content_text LONGTEXT NULL,
    content_markdown LONGTEXT NULL,
    category VARCHAR(100) NOT NULL DEFAULT 'UNCLASSIFIED',
    category_confidence DECIMAL(5,4) NULL,
    metadata_json JSON NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'ACTIVE',
    CONSTRAINT fk_article_source FOREIGN KEY (source_id) REFERENCES source(id) ON DELETE SET NULL,
    UNIQUE KEY uk_article_url_hash (url_hash),
    KEY idx_article_source_published (source_id, published_at),
    KEY idx_article_category_captured (category, captured_at),
    KEY idx_article_content_hash (content_hash)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE article_keyword (
    article_id BIGINT UNSIGNED NOT NULL,
    keyword_id BIGINT UNSIGNED NOT NULL,
    match_count INT NOT NULL DEFAULT 1,
    PRIMARY KEY (article_id, keyword_id),
    CONSTRAINT fk_article_keyword_article FOREIGN KEY (article_id) REFERENCES article(id) ON DELETE CASCADE,
    CONSTRAINT fk_article_keyword_keyword FOREIGN KEY (keyword_id) REFERENCES keyword(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE notification (
    id BIGINT UNSIGNED PRIMARY KEY AUTO_INCREMENT,
    article_id BIGINT UNSIGNED NULL,
    task_run_id BIGINT UNSIGNED NULL,
    channel VARCHAR(32) NOT NULL DEFAULT 'EMAIL',
    recipient VARCHAR(500) NOT NULL,
    payload_json JSON NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
    sent_at DATETIME NULL,
    error_message TEXT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notification_article FOREIGN KEY (article_id) REFERENCES article(id) ON DELETE CASCADE,
    CONSTRAINT fk_notification_task_run FOREIGN KEY (task_run_id) REFERENCES task_run(id) ON DELETE SET NULL,
    KEY idx_notification_status_created (status, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
