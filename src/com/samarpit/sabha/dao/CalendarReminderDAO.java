package com.samarpit.sabha.dao;

import com.samarpit.sabha.config.DatabaseConfig;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

public class CalendarReminderDAO {

    public Map<Long, String> findLinksByUserId(long userId) throws SQLException {
        String sql = "SELECT sabha_id, COALESCE(event_link, '') AS event_link FROM calendar_reminders WHERE user_id = ?";
        Map<Long, String> map = new HashMap<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    map.put(rs.getLong("sabha_id"), rs.getString("event_link"));
                }
            }
        }
        return map;
    }

    public String findEventId(long userId, long sabhaId) throws SQLException {
        String sql = "SELECT google_event_id FROM calendar_reminders WHERE user_id = ? AND sabha_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setLong(2, sabhaId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString("google_event_id") : null;
            }
        }
    }

    public Map<Long, String> findEventIdsBySabhaId(long sabhaId) throws SQLException {
        String sql = "SELECT user_id, google_event_id FROM calendar_reminders WHERE sabha_id = ? AND google_event_id IS NOT NULL";
        Map<Long, String> map = new HashMap<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, sabhaId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    map.put(rs.getLong("user_id"), rs.getString("google_event_id"));
                }
            }
        }
        return map;
    }

    public void saveReminder(long userId, long sabhaId, String googleEventId, String eventLink) throws SQLException {
        String sql = "INSERT INTO calendar_reminders (user_id, sabha_id, google_event_id, event_link) "
                + "VALUES (?, ?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE google_event_id = VALUES(google_event_id), event_link = VALUES(event_link)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setLong(2, sabhaId);
            ps.setString(3, googleEventId);
            ps.setString(4, eventLink);
            ps.executeUpdate();
        }
    }

    public void deleteByUserId(long userId) throws SQLException {
        String sql = "DELETE FROM calendar_reminders WHERE user_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.executeUpdate();
        }
    }
}
