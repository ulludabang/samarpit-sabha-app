-- ==============================================================================
-- SAMARPIT IRANIWADI - MySQL 8.0 Relational Schema
-- Stack: Java 17+ / Jakarta Servlets & JSP / JDBC / MySQL 8.0 / jBCrypt / Tomcat 10.1
-- ==============================================================================

CREATE DATABASE IF NOT EXISTS samarpit_sabha
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE samarpit_sabha;

-- 1. Users & Role-Based Access Control (BCrypt + Google OAuth 2.0)
CREATE TABLE IF NOT EXISTS users (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    email VARCHAR(255) NOT NULL,
    password_hash VARCHAR(100) NULL,
    google_sub VARCHAR(64) NULL,
    avatar_url VARCHAR(512) NULL,
    name VARCHAR(150) NOT NULL,
    role ENUM('admin', 'viewer') NOT NULL DEFAULT 'viewer',
    status ENUM('approved', 'pending') NOT NULL DEFAULT 'approved',
    request_note VARCHAR(500) NULL,
    calendar_sync_enabled TINYINT(1) NOT NULL DEFAULT 0,
    google_refresh_token TEXT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_users_email (email),
    UNIQUE KEY uk_users_google_sub (google_sub),
    INDEX idx_users_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. Bhulku (Children) Directory
CREATE TABLE IF NOT EXISTS children (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    name VARCHAR(150) NOT NULL,
    cls VARCHAR(100) NULL,
    age TINYINT UNSIGNED NULL,
    hobby VARCHAR(255) NULL,
    phone VARCHAR(255) NULL,
    address TEXT NULL,
    food VARCHAR(255) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    INDEX idx_children_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. Sabhas Schedule
CREATE TABLE IF NOT EXISTS sabhas (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    sabha_date DATE NOT NULL,
    sabha_time TIME NULL,
    topic VARCHAR(255) NOT NULL,
    host VARCHAR(150) NULL,
    recap TEXT NULL,
    ended TINYINT(1) NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    INDEX idx_sabhas_date (sabha_date DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4. Attendance Records (1 = Present, 0 = Absent)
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 5. Activity Audit Logs (Rolling 24-hour window enforced by ActivityLogDAO)
CREATE TABLE IF NOT EXISTS activity_logs (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    action VARCHAR(255) NOT NULL,
    user_email VARCHAR(255) NOT NULL,
    user_name VARCHAR(150) NULL,
    details TEXT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    INDEX idx_activity_logs_created (created_at DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 6. Google Calendar Reminders tracking per user & sabha
CREATE TABLE IF NOT EXISTS calendar_reminders (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id BIGINT UNSIGNED NOT NULL,
    sabha_id BIGINT UNSIGNED NOT NULL,
    google_event_id VARCHAR(255) NULL,
    event_link VARCHAR(512) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_cal_user_sabha (user_id, sabha_id),
    CONSTRAINT fk_cal_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_cal_sabha FOREIGN KEY (sabha_id) REFERENCES sabhas(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Pre-seed Master Admin (password hash is also ensured/initialized at startup via jBCrypt)
INSERT INTO users (email, password_hash, name, role, status)
VALUES ('ulludabang@gmail.com', NULL, 'Master Admin', 'admin', 'approved')
ON DUPLICATE KEY UPDATE role = 'admin', status = 'approved';
