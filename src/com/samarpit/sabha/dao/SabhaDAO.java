package com.samarpit.sabha.dao;

import com.samarpit.sabha.config.DatabaseConfig;
import com.samarpit.sabha.model.Sabha;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Time;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class SabhaDAO {

    public List<Sabha> findAllWithCounts() throws SQLException {
        String sql = "SELECT s.id, s.sabha_date, s.sabha_time, s.topic, s.host, s.recap, s.ended, "
                + "COUNT(a.id) AS marked_count, "
                + "COALESCE(SUM(CASE WHEN a.status = 1 THEN 1 ELSE 0 END), 0) AS present_count "
                + "FROM sabhas s "
                + "LEFT JOIN attendance a ON a.sabha_id = s.id "
                + "GROUP BY s.id, s.sabha_date, s.sabha_time, s.topic, s.host, s.recap, s.ended "
                + "ORDER BY s.sabha_date ASC, s.sabha_time ASC, s.id ASC";
        List<Sabha> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        }
        return list;
    }

    public Sabha findById(long id) throws SQLException {
        String sql = "SELECT id, sabha_date, sabha_time, topic, host, recap, ended, 0 AS marked_count, 0 AS present_count "
                + "FROM sabhas WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    public void create(Sabha s) throws SQLException {
        String sql = "INSERT INTO sabhas (sabha_date, sabha_time, topic, host, recap, ended) VALUES (?, ?, ?, ?, ?, 0)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setDate(1, Date.valueOf(s.getDate()));
            if (s.getTime() != null) {
                ps.setTime(2, Time.valueOf(s.getTime()));
            } else {
                ps.setNull(2, Types.TIME);
            }
            ps.setString(3, s.getTopic().trim());
            setNullable(ps, 4, s.getHost());
            setNullable(ps, 5, s.getRecap());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    s.setId(keys.getLong(1));
                }
            }
        }
    }

    public void update(Sabha s) throws SQLException {
        String sql = "UPDATE sabhas SET sabha_date = ?, sabha_time = ?, topic = ?, host = ?, recap = ? WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(s.getDate()));
            if (s.getTime() != null) {
                ps.setTime(2, Time.valueOf(s.getTime()));
            } else {
                ps.setNull(2, Types.TIME);
            }
            ps.setString(3, s.getTopic().trim());
            setNullable(ps, 4, s.getHost());
            setNullable(ps, 5, s.getRecap());
            ps.setLong(6, s.getId());
            ps.executeUpdate();
        }
    }

    public void endSabha(long id) throws SQLException {
        String sql = "UPDATE sabhas SET ended = 1 WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.executeUpdate();
        }
    }

    public void delete(long id) throws SQLException {
        String sql = "DELETE FROM sabhas WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.executeUpdate();
        }
    }

    private void setNullable(PreparedStatement ps, int index, String val) throws SQLException {
        if (val == null || val.isBlank()) {
            ps.setNull(index, Types.VARCHAR);
        } else {
            ps.setString(index, val.trim());
        }
    }

    private Sabha mapRow(ResultSet rs) throws SQLException {
        Sabha s = new Sabha();
        s.setId(rs.getLong("id"));
        Date d = rs.getDate("sabha_date");
        s.setDate(d != null ? d.toLocalDate() : null);
        Time t = rs.getTime("sabha_time");
        s.setTime(t != null ? t.toLocalTime() : null);
        s.setTopic(rs.getString("topic"));
        s.setHost(rs.getString("host"));
        s.setRecap(rs.getString("recap"));
        s.setEnded(rs.getBoolean("ended"));
        s.setMarkedCount(rs.getInt("marked_count"));
        s.setPresentCount(rs.getInt("present_count"));
        return s;
    }
}
