package com.samarpit.sabha.dao;

import com.samarpit.sabha.config.DatabaseConfig;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

public class AttendanceDAO {

    public Map<Long, Integer> findMapBySabhaId(long sabhaId) throws SQLException {
        String sql = "SELECT child_id, status FROM attendance WHERE sabha_id = ?";
        Map<Long, Integer> map = new HashMap<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, sabhaId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    map.put(rs.getLong("child_id"), rs.getInt("status"));
                }
            }
        }
        return map;
    }

    public Integer findStatus(long sabhaId, long childId) throws SQLException {
        String sql = "SELECT status FROM attendance WHERE sabha_id = ? AND child_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, sabhaId);
            ps.setLong(2, childId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt("status") : null;
            }
        }
    }

    public void upsert(long sabhaId, long childId, int status) throws SQLException {
        String sql = "INSERT INTO attendance (sabha_id, child_id, status) VALUES (?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE status = VALUES(status)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, sabhaId);
            ps.setLong(2, childId);
            ps.setInt(3, status);
            ps.executeUpdate();
        }
    }

    public void deleteEntry(long sabhaId, long childId) throws SQLException {
        String sql = "DELETE FROM attendance WHERE sabha_id = ? AND child_id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, sabhaId);
            ps.setLong(2, childId);
            ps.executeUpdate();
        }
    }

    public int markAllPresent(long sabhaId) throws SQLException {
        String sql = "INSERT INTO attendance (sabha_id, child_id, status) "
                + "SELECT ?, id, 1 FROM children "
                + "ON DUPLICATE KEY UPDATE status = 1";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, sabhaId);
            return ps.executeUpdate();
        }
    }
}
