package com.samarpit.sabha.dao;

import com.samarpit.sabha.config.DatabaseConfig;
import com.samarpit.sabha.infra.RedisClient;
import com.samarpit.sabha.model.Child;
import com.samarpit.sabha.util.FieldCryptoUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ChildDAO {
    private static final String REDIS_COUNT_KEY = "sabha:children:count";

    public List<Child> findAllWithStats(String searchQuery) throws SQLException {
        boolean hasSearch = searchQuery != null && !searchQuery.isBlank();
        boolean sqlFilter = hasSearch && !FieldCryptoUtil.isEnabled();
        StringBuilder sql = new StringBuilder(
                "SELECT c.id, c.name, c.cls, c.age, c.hobby, c.phone, c.address, c.food, "
                + "COUNT(a.id) AS marked_count, "
                + "COALESCE(SUM(CASE WHEN a.status = 1 THEN 1 ELSE 0 END), 0) AS present_count "
                + "FROM children c "
                + "LEFT JOIN attendance a ON a.child_id = c.id ");
        if (sqlFilter) {
            sql.append("WHERE LOWER(CONCAT_WS(' ', c.name, c.cls, c.phone)) LIKE ? ");
        }
        sql.append("GROUP BY c.id, c.name, c.cls, c.age, c.hobby, c.phone, c.address, c.food ");
        sql.append("ORDER BY c.name ASC");

        List<Child> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            if (sqlFilter) {
                ps.setString(1, "%" + searchQuery.trim().toLowerCase() + "%");
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }

        // When AES-256-GCM PII encryption is active, filter decrypted records in memory
        if (hasSearch && !sqlFilter) {
            String term = searchQuery.trim().toLowerCase();
            list.removeIf(c -> {
                String hay = (c.getName() + " " + (c.getCls() != null ? c.getCls() : "")
                        + " " + (c.getPhone() != null ? c.getPhone() : "")).toLowerCase();
                return !hay.contains(term);
            });
        }
        return list;
    }

    public List<String> findAllNames() throws SQLException {
        String sql = "SELECT name FROM children ORDER BY name ASC";
        List<String> names = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                names.add(rs.getString("name"));
            }
        }
        return names;
    }

    public List<Child> findByIdsWithStats(List<Long> ids) throws SQLException {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        String placeholders = String.join(",", Collections.nCopies(ids.size(), "?"));
        String sql = "SELECT c.id, c.name, c.cls, c.age, c.hobby, c.phone, c.address, c.food, "
                + "COUNT(a.id) AS marked_count, "
                + "COALESCE(SUM(CASE WHEN a.status = 1 THEN 1 ELSE 0 END), 0) AS present_count "
                + "FROM children c "
                + "LEFT JOIN attendance a ON a.child_id = c.id "
                + "WHERE c.id IN (" + placeholders + ") "
                + "GROUP BY c.id, c.name, c.cls, c.age, c.hobby, c.phone, c.address, c.food "
                + "ORDER BY c.name ASC";
        List<Child> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < ids.size(); i++) {
                ps.setLong(i + 1, ids.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        return list;
    }

    public int countAll() throws SQLException {
        String cached = RedisClient.get(REDIS_COUNT_KEY);
        if (cached != null) {
            try {
                return Integer.parseInt(cached.trim());
            } catch (NumberFormatException ignored) {
            }
        }
        String sql = "SELECT COUNT(*) FROM children";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            int count = rs.next() ? rs.getInt(1) : 0;
            RedisClient.setEx(REDIS_COUNT_KEY, 60, String.valueOf(count));
            return count;
        }
    }

    public Child findById(long id) throws SQLException {
        String sql = "SELECT id, name, cls, age, hobby, phone, address, food, 0 AS marked_count, 0 AS present_count "
                + "FROM children WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    public void create(Child c) throws SQLException {
        String sql = "INSERT INTO children (name, cls, age, hobby, phone, address, food) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bindFields(ps, c);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    c.setId(keys.getLong(1));
                }
            }
        }
        RedisClient.del(REDIS_COUNT_KEY);
    }

    public void update(Child c) throws SQLException {
        String sql = "UPDATE children SET name = ?, cls = ?, age = ?, hobby = ?, phone = ?, address = ?, food = ? WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            bindFields(ps, c);
            ps.setLong(8, c.getId());
            ps.executeUpdate();
        }
    }

    public void delete(long id) throws SQLException {
        String sql = "DELETE FROM children WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.executeUpdate();
        }
        RedisClient.del(REDIS_COUNT_KEY);
    }

    private void bindFields(PreparedStatement ps, Child c) throws SQLException {
        ps.setString(1, c.getName().trim());
        setNullable(ps, 2, c.getCls());
        if (c.getAge() != null) {
            ps.setInt(3, c.getAge());
        } else {
            ps.setNull(3, Types.TINYINT);
        }
        setNullable(ps, 4, c.getHobby());
        setNullable(ps, 5, FieldCryptoUtil.encrypt(c.getPhone()));
        setNullable(ps, 6, FieldCryptoUtil.encrypt(c.getAddress()));
        setNullable(ps, 7, c.getFood());
    }

    private void setNullable(PreparedStatement ps, int index, String val) throws SQLException {
        if (val == null || val.isBlank()) {
            ps.setNull(index, Types.VARCHAR);
        } else {
            ps.setString(index, val.trim());
        }
    }

    private Child mapRow(ResultSet rs) throws SQLException {
        Child c = new Child();
        c.setId(rs.getLong("id"));
        c.setName(rs.getString("name"));
        c.setCls(rs.getString("cls"));
        int age = rs.getInt("age");
        c.setAge(rs.wasNull() ? null : age);
        c.setHobby(rs.getString("hobby"));
        c.setPhone(FieldCryptoUtil.decrypt(rs.getString("phone")));
        c.setAddress(FieldCryptoUtil.decrypt(rs.getString("address")));
        c.setFood(rs.getString("food"));
        c.setMarkedCount(rs.getInt("marked_count"));
        c.setPresentCount(rs.getInt("present_count"));
        return c;
    }
}
