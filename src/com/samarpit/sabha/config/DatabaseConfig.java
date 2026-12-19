package com.samarpit.sabha.config;

import com.samarpit.sabha.util.FieldCryptoUtil;
import jakarta.servlet.ServletContext;
import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Central JDBC connection manager for MySQL 8.0.
 * Priority: Environment variables (Docker/Prod) > WEB-INF/db.local.properties > WEB-INF/db.properties.
 */
public final class DatabaseConfig {
    private static volatile String dbUrl =
            "jdbc:mysql://localhost:3306/samarpit_sabha?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata&characterEncoding=UTF-8";
    private static volatile String dbUser = "root";
    private static volatile String dbPassword = "";
    private static volatile String masterAdminEmail = "ulludabang@gmail.com";
    private static volatile String masterAdminDefaultPassword = "Admin@123";
    private static volatile String googleClientId = "";
    private static volatile String googleClientSecret = "";
    private static volatile String googleRedirectUri = "";
    private static volatile boolean initialized = false;

    private DatabaseConfig() {
    }

    public static synchronized void init(ServletContext ctx) {
        if (initialized) {
            return;
        }
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("MySQL JDBC driver not found on classpath", e);
        }

        Properties props = new Properties();
        loadProperties(ctx, "/WEB-INF/db.properties", props);
        loadProperties(ctx, "/WEB-INF/db.local.properties", props);

        String explicitUrl = System.getenv("DB_URL");
        String dbHost = System.getenv("DB_HOST");
        if (explicitUrl != null && !explicitUrl.isBlank()) {
            dbUrl = explicitUrl.trim();
        } else if (dbHost != null && !dbHost.isBlank()) {
            String port = resolve("DB_PORT", null, "3306").trim();
            String name = resolve("DB_NAME", null, "defaultdb").trim();
            String sslMode = resolve("DB_SSL_MODE", null, "REQUIRED").trim();
            dbUrl = "jdbc:mysql://" + dbHost.trim() + ":" + port + "/" + name
                    + "?sslMode=" + sslMode
                    + "&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata&characterEncoding=UTF-8";
        } else {
            dbUrl = resolve("DB_URL", props.getProperty("db.url"), dbUrl);
        }

        dbUser = resolve("DB_USER", props.getProperty("db.user"), dbUser);
        dbPassword = resolve("DB_PASS", props.getProperty("db.password"), dbPassword);
        masterAdminEmail = resolve("MASTER_ADMIN_EMAIL", props.getProperty("master.admin.email"), masterAdminEmail)
                .toLowerCase().trim();
        masterAdminDefaultPassword = resolve("MASTER_ADMIN_PASSWORD",
                props.getProperty("master.admin.defaultPassword"), masterAdminDefaultPassword);
        googleClientId = resolve("GOOGLE_CLIENT_ID", props.getProperty("google.client.id"), "").trim();
        googleClientSecret = resolve("GOOGLE_CLIENT_SECRET", props.getProperty("google.client.secret"), "").trim();
        googleRedirectUri = resolve("GOOGLE_REDIRECT_URI", props.getProperty("google.redirect.uri"), "").trim();

        String piiKey = resolve("PII_ENCRYPTION_KEY", props.getProperty("pii.encryption.key"), "").trim();
        FieldCryptoUtil.configureKey(piiKey);

        initialized = true;
    }

    private static void loadProperties(ServletContext ctx, String path, Properties target) {
        if (ctx == null) {
            return;
        }
        try (InputStream in = ctx.getResourceAsStream(path)) {
            if (in != null) {
                target.load(in);
            }
        } catch (IOException ignored) {
            // Optional override file may not exist
        }
    }

    private static String resolve(String envKey, String propVal, String fallback) {
        String envVal = System.getenv(envKey);
        if (envVal != null && !envVal.isEmpty()) {
            return envVal;
        }
        if (propVal != null) {
            return propVal;
        }
        return fallback;
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(dbUrl, dbUser, dbPassword);
    }

    public static String getMasterAdminEmail() {
        return masterAdminEmail;
    }

    public static String getMasterAdminDefaultPassword() {
        return masterAdminDefaultPassword;
    }

    public static String getGoogleClientId() {
        return googleClientId;
    }

    public static String getGoogleClientSecret() {
        return googleClientSecret;
    }

    public static String getGoogleRedirectUri() {
        return googleRedirectUri;
    }

    public static boolean isGoogleOAuthConfigured() {
        return !googleClientId.isEmpty() && !googleClientSecret.isEmpty();
    }
}
