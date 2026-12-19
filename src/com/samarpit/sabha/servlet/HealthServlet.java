package com.samarpit.sabha.servlet;

import com.samarpit.sabha.config.DatabaseConfig;
import com.samarpit.sabha.infra.EventBusClient;
import com.samarpit.sabha.infra.RedisClient;
import com.samarpit.sabha.infra.S3StorageService;
import com.samarpit.sabha.infra.SearchIndexClient;
import com.samarpit.sabha.util.FieldCryptoUtil;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.Connection;

@WebServlet("/health")
public class HealthServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String node = System.getenv("APP_NODE_NAME");
        if (node == null || node.isBlank()) {
            node = "primary";
        }
        String mysqlStatus = checkMySql() ? "up" : "down";
        String redisStatus = !RedisClient.isEnabled() ? "disabled" : (RedisClient.ping() ? "up" : "down");
        String rabbitStatus = !EventBusClient.isEnabled() ? "disabled" : (EventBusClient.ping() ? "up" : "down");
        String esStatus = !SearchIndexClient.isEnabled() ? "disabled" : (SearchIndexClient.ping() ? "up" : "down");
        String s3Status = !S3StorageService.isEnabled() ? "disabled" : (S3StorageService.ping() ? "up" : "down");
        String piiStatus = FieldCryptoUtil.isEnabled() ? "aes-256-gcm" : "disabled";

        resp.setStatus(HttpServletResponse.SC_OK);
        resp.setContentType("application/json; charset=UTF-8");
        resp.setHeader("X-App-Node", node);
        resp.getWriter().write("{\"status\":\"ok\",\"node\":\"" + node + "\","
                + "\"security\":{\"piiEncryption\":\"" + piiStatus + "\",\"rateLimit\":\"active\",\"csp\":\"strict\"},"
                + "\"components\":{"
                + "\"mysql\":\"" + mysqlStatus + "\","
                + "\"redis\":\"" + redisStatus + "\","
                + "\"rabbitmq\":\"" + rabbitStatus + "\","
                + "\"elasticsearch\":\"" + esStatus + "\","
                + "\"s3\":\"" + s3Status + "\""
                + "}}");
    }

    private boolean checkMySql() {
        try (Connection conn = DatabaseConfig.getConnection()) {
            return conn != null && conn.isValid(2);
        } catch (Exception e) {
            return false;
        }
    }
}
