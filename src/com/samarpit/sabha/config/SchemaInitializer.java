package com.samarpit.sabha.config;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Idempotently creates the MySQL 8.0 tables on startup so fresh cloud databases
 * (Aiven, TiDB, Railway, Docker) work immediately with zero manual SQL steps.
 */
public final class SchemaInitializer {

    private SchemaInitializer() {
    }

    public static void ensureTablesExist() throws SQLException {
        String[] ddlStatements = {
                """
                CREATE TABLE IF NOT EXISTS users (
                    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
                    email VARCHAR(255) NOT NULL,
                    password_hash VARCHAR(100) NULL,
                    google_sub VARCHAR(64) NULL,
                    avatar_url VARCHAR(512) NULL,
                    name VARCHAR(150) NOT NULL,
                    role ENUM('admin', 'viewer') NOT NULL DEFAULT 'viewer',
                    status ENUM('approved', 'pending') NOT NULL DEFAULT 'pending',
                    request_note VARCHAR(500) NULL,
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                    PRIMARY KEY (id),
                    UNIQUE KEY uk_users_email (email),
                    UNIQUE KEY uk_users_google_sub (google_sub),
                    INDEX idx_users_status (status)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """,
                """
                CREATE TABLE IF NOT EXISTS children (
                    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
                    name VARCHAR(150) NOT NULL,
                    cls VARCHAR(100) NULL,
                    age TINYINT UNSIGNED NULL,
                    hobby VARCHAR(255) NULL,
                    phone VARCHAR(40) NULL,
                    address TEXT NULL,
                    food VARCHAR(255) NULL,
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                    PRIMARY KEY (id),
                    INDEX idx_children_name (name)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """,
                """
                CREATE TABLE IF NOT EXISTS sabhas (
                    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
                    sabha_date DATE NOT NULL,
                    topic VARCHAR(255) NOT NULL,
                    host VARCHAR(150) NULL,
                    recap TEXT NULL,
                    ended TINYINT(1) NOT NULL DEFAULT 0,
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                    PRIMARY KEY (id),
                    INDEX idx_sabhas_date (sabha_date DESC)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """,
                """
                CREATE TABLE IF NOT EXISTS attendance (
                    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
                    sabha_id BIGINT UNSIGNED NOT NULL,
                    child_id BIGINT UNSIGNED NOT NULL,
                    status TINYINT NOT NULL DEFAULT 1,
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                    PRIMARY KEY (id),
                    UNIQUE KEY unique_sabha_child_att (sabha_id, child_id),
                    INDEX idx_attendance_sabha_id (sabha_id),
                    INDEX idx_attendance_child_id (child_id),
                    CONSTRAINT fk_attendance_sabha FOREIGN KEY (sabha_id) REFERENCES sabhas(id) ON DELETE CASCADE,
                    CONSTRAINT fk_attendance_child FOREIGN KEY (child_id) REFERENCES children(id) ON DELETE CASCADE
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """,
                """
                CREATE TABLE IF NOT EXISTS activity_logs (
                    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
                    action VARCHAR(255) NOT NULL,
                    user_email VARCHAR(255) NOT NULL,
                    user_name VARCHAR(150) NULL,
                    details TEXT NULL,
                    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    PRIMARY KEY (id),
                    INDEX idx_activity_logs_created (created_at DESC)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """
        };

        try (Connection conn = DatabaseConfig.getConnection();
             Statement st = conn.createStatement()) {
            for (String ddl : ddlStatements) {
                st.execute(ddl);
            }
        }
    }
}
