package com.samarpit.sabha.dao;

import com.samarpit.sabha.config.DatabaseConfig;
import com.samarpit.sabha.model.Child;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class ChildDAO {

    public List<Child> findAllWithStats(String searchQuery) throws SQLException {
        boolean hasSearch = searchQuery != null && !searchQuery.isBlank();
        StringBuilder sql = new StringBuilder(
                "SELECT c.id, c.name, c.cls, c.age, c.hobby, c.phone, c.address, c.food, "
                + "COUNT(a.id) AS marked_count, "
                + "COALESCE(SUM(CASE WHEN a.status = 1 THEN 1 ELSE 0 END), 0) AS present_count "
                + "FROM children c "
                + "LEFT JOIN attendance a ON a.child_id = c.id ");
        if (hasSearch) {
            sql.append("WHERE LOWER(CONCAT_WS(' ', c.name, c.cls, c.phone)) LIKE ? ");
        }
        sql.append("GROUP BY c.id, c.name, c.cls, c.age, c.hobby, c.phone, c.address, c.food ");
        sql.append("ORDER BY c.name ASC");

        List<Child> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            if (hasSearch) {
                ps.setString(1, "%" + searchQuery.trim().toLowerCase() + "%");
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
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

    public int countAll() throws SQLException {
        String sql = "SELECT COUNT(*) FROM children";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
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
             PreparedStatement ps = conn.prepareStatement(sql)) {
            bindFields(ps, c);
            ps.executeUpdate();
        }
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
        setNullable(ps, 5, c.getPhone());
        setNullable(ps, 6, c.getAddress());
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
        c.setPhone(rs.getString("phone"));
        c.setAddress(rs.getString("address"));
        c.setFood(rs.getString("food"));
        c.setMarkedCount(rs.getInt("marked_count"));
        c.setPresentCount(rs.getInt("present_count"));
        return c;
    }
}
