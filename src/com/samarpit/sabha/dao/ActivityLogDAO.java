package com.samarpit.sabha.dao;

import com.samarpit.sabha.config.DatabaseConfig;
import com.samarpit.sabha.model.ActivityLog;
import com.samarpit.sabha.model.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Rolling 24-hour activity audit logs DAO.
 */
public class ActivityLogDAO {

    public void log(User actor, String action, String details) {
        String email = actor != null ? actor.getEmail() : "system";
        String name = actor != null ? actor.getName() : "System";
        try (Connection conn = DatabaseConfig.getConnection()) {
            purgeOlderThan24h(conn);
            String sql = "INSERT INTO activity_logs (action, user_email, user_name, details) VALUES (?, ?, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, action);
                ps.setString(2, email);
                ps.setString(3, name);
                ps.setString(4, details != null ? details : "");
                ps.executeUpdate();
            }
        } catch (SQLException ignored) {
            // Audit log failures should not block primary user actions
        }
    }

    public List<ActivityLog> findRecent24h() throws SQLException {
        return queryLogs(
                "SELECT id, action, user_email, user_name, details, created_at "
                + "FROM activity_logs "
                + "WHERE created_at >= NOW() - INTERVAL 24 HOUR "
                + "ORDER BY created_at DESC, id DESC LIMIT 200"
        );
    }

    public List<ActivityLog> findRecentSabhaUpdates24h() throws SQLException {
        return queryLogs(
                "SELECT id, action, user_email, user_name, details, created_at "
                + "FROM activity_logs "
                + "WHERE created_at >= NOW() - INTERVAL 24 HOUR "
                + "AND (action LIKE 'Created new sabha:%' "
                + "  OR action LIKE 'Updated sabha:%' "
                + "  OR action LIKE 'Ended sabha:%' "
                + "  OR action LIKE 'Deleted sabha:%') "
                + "ORDER BY created_at DESC, id DESC LIMIT 200"
        );
    }

    private List<ActivityLog> queryLogs(String sql) throws SQLException {
        List<ActivityLog> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection()) {
            purgeOlderThan24h(conn);
            try (PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ActivityLog log = new ActivityLog();
                    log.setId(rs.getLong("id"));
                    log.setAction(rs.getString("action"));
                    log.setUserEmail(rs.getString("user_email"));
                    log.setUserName(rs.getString("user_name"));
                    log.setDetails(rs.getString("details"));
                    log.setCreatedAt(rs.getTimestamp("created_at"));
                    list.add(log);
                }
            }
        }
        return list;
    }

    public void clearAll() throws SQLException {
        String sql = "DELETE FROM activity_logs";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.executeUpdate();
        }
    }

    private void purgeOlderThan24h(Connection conn) throws SQLException {
        String sql = "DELETE FROM activity_logs WHERE created_at < NOW() - INTERVAL 24 HOUR";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.executeUpdate();
        }
    }
}
