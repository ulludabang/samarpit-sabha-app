package com.samarpit.sabha.dao;

import com.samarpit.sabha.config.DatabaseConfig;
import com.samarpit.sabha.model.User;
import com.samarpit.sabha.util.FieldCryptoUtil;
import com.samarpit.sabha.util.PasswordUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class UserDAO {
    private static final String SELECT_COLS =
            "id, email, password_hash, google_sub, avatar_url, name, role, status, request_note, "
            + "calendar_sync_enabled, google_refresh_token, created_at, updated_at";

    public record OAuthUpsertResult(User user, boolean created) {
    }

    public void ensureMasterAdmin(String masterEmail, String defaultPassword) throws SQLException {
        String emailNorm = masterEmail.toLowerCase().trim();
        User existing = findByEmail(emailNorm);
        if (existing == null) {
            String sql = "INSERT INTO users (email, password_hash, name, role, status) VALUES (?, ?, 'Master Admin', 'admin', 'approved')";
            try (Connection conn = DatabaseConfig.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, emailNorm);
                ps.setString(2, PasswordUtil.hashPassword(defaultPassword));
                ps.executeUpdate();
            }
        } else {
            boolean needsHash = existing.getPasswordHash() == null || existing.getPasswordHash().isBlank();
            boolean needsPromote = !"admin".equalsIgnoreCase(existing.getRole())
                    || !"approved".equalsIgnoreCase(existing.getStatus());
            if (needsHash || needsPromote) {
                String sql = needsHash
                        ? "UPDATE users SET password_hash = ?, role = 'admin', status = 'approved' WHERE id = ?"
                        : "UPDATE users SET role = 'admin', status = 'approved' WHERE id = ?";
                try (Connection conn = DatabaseConfig.getConnection();
                     PreparedStatement ps = conn.prepareStatement(sql)) {
                    if (needsHash) {
                        ps.setString(1, PasswordUtil.hashPassword(defaultPassword));
                        ps.setLong(2, existing.getId());
                    } else {
                        ps.setLong(1, existing.getId());
                    }
                    ps.executeUpdate();
                }
            }
        }
    }

    public User findByEmail(String email) throws SQLException {
        if (email == null || email.isBlank()) {
            return null;
        }
        String sql = "SELECT " + SELECT_COLS + " FROM users WHERE email = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email.toLowerCase().trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    public User findByGoogleSub(String googleSub) throws SQLException {
        if (googleSub == null || googleSub.isBlank()) {
            return null;
        }
        String sql = "SELECT " + SELECT_COLS + " FROM users WHERE google_sub = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, googleSub.trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    public User findById(long id) throws SQLException {
        String sql = "SELECT " + SELECT_COLS + " FROM users WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    public OAuthUpsertResult findOrCreateGoogleUser(String email, String name, String googleSub, String avatarUrl)
            throws SQLException {
        String emailNorm = email.toLowerCase().trim();
        String displayName = (name != null && !name.isBlank())
                ? name.trim()
                : (emailNorm.contains("@") ? emailNorm.substring(0, emailNorm.indexOf('@')) : emailNorm);
        boolean isMaster = emailNorm.equals(DatabaseConfig.getMasterAdminEmail());

        User existing = findByGoogleSub(googleSub);
        if (existing == null) {
            existing = findByEmail(emailNorm);
        }

        if (existing != null) {
            String role = isMaster ? "admin" : existing.getRole();
            String status = isMaster ? "approved" : existing.getStatus();
            String sql = "UPDATE users SET google_sub = ?, avatar_url = ?, name = ?, role = ?, status = ? WHERE id = ?";
            try (Connection conn = DatabaseConfig.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, googleSub != null && !googleSub.isBlank() ? googleSub.trim() : existing.getGoogleSub());
                ps.setString(2, avatarUrl != null && !avatarUrl.isBlank() ? avatarUrl.trim() : existing.getAvatarUrl());
                ps.setString(3, displayName);
                ps.setString(4, role);
                ps.setString(5, status);
                ps.setLong(6, existing.getId());
                ps.executeUpdate();
            }
            return new OAuthUpsertResult(findById(existing.getId()), false);
        }

        String role = isMaster ? "admin" : "viewer";
        String status = "approved";
        String sql = "INSERT INTO users (email, password_hash, google_sub, avatar_url, name, role, status) "
                + "VALUES (?, NULL, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, emailNorm);
            ps.setString(2, googleSub != null && !googleSub.isBlank() ? googleSub.trim() : null);
            ps.setString(3, avatarUrl != null && !avatarUrl.isBlank() ? avatarUrl.trim() : null);
            ps.setString(4, displayName);
            ps.setString(5, role);
            ps.setString(6, status);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return new OAuthUpsertResult(findById(keys.getLong(1)), true);
                }
            }
        }
        return new OAuthUpsertResult(findByEmail(emailNorm), true);
    }

    public User register(String email, String name, String plainPassword) throws SQLException {
        String emailNorm = email.toLowerCase().trim();
        String hash = PasswordUtil.hashPassword(plainPassword);
        User existing = findByEmail(emailNorm);

        if (existing != null) {
            if (existing.getPasswordHash() != null && !existing.getPasswordHash().isBlank()) {
                throw new IllegalStateException("An account with this email already exists.");
            }
            // Pre-approved admin completing registration: preserve role & status
            String sql = "UPDATE users SET password_hash = ?, name = ? WHERE id = ?";
            try (Connection conn = DatabaseConfig.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, hash);
                ps.setString(2, name.trim());
                ps.setLong(3, existing.getId());
                ps.executeUpdate();
            }
            return findById(existing.getId());
        }

        boolean isMaster = emailNorm.equals(DatabaseConfig.getMasterAdminEmail());
        String role = isMaster ? "admin" : "viewer";
        String status = "approved";

        String sql = "INSERT INTO users (email, password_hash, name, role, status) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, emailNorm);
            ps.setString(2, hash);
            ps.setString(3, name.trim());
            ps.setString(4, role);
            ps.setString(5, status);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return findById(keys.getLong(1));
                }
            }
        }
        return findByEmail(emailNorm);
    }

    public List<User> findPendingRequests() throws SQLException {
        String sql = "SELECT " + SELECT_COLS
                + " FROM users WHERE status = 'pending' AND email <> ? ORDER BY updated_at DESC";
        List<User> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, DatabaseConfig.getMasterAdminEmail());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        return list;
    }

    public int countPendingRequests() throws SQLException {
        String sql = "SELECT COUNT(*) FROM users WHERE status = 'pending' AND email <> ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, DatabaseConfig.getMasterAdminEmail());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public List<User> findApprovedAdmins() throws SQLException {
        String sql = "SELECT " + SELECT_COLS
                + " FROM users WHERE role = 'admin' AND status = 'approved' "
                + "ORDER BY (email = ?) DESC, name ASC";
        List<User> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, DatabaseConfig.getMasterAdminEmail());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        return list;
    }

    public void approveAsAdmin(String email) throws SQLException {
        String emailNorm = email.toLowerCase().trim();
        String defaultName = emailNorm.contains("@") ? emailNorm.substring(0, emailNorm.indexOf('@')) : emailNorm;
        String sql = "INSERT INTO users (email, password_hash, name, role, status) VALUES (?, NULL, ?, 'admin', 'approved') "
                + "ON DUPLICATE KEY UPDATE role = 'admin', status = 'approved'";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, emailNorm);
            ps.setString(2, defaultName);
            ps.executeUpdate();
        }
    }

    public void setViewerApproved(String email) throws SQLException {
        String emailNorm = email.toLowerCase().trim();
        if (emailNorm.equals(DatabaseConfig.getMasterAdminEmail())) {
            throw new IllegalArgumentException("Cannot modify Master Admin.");
        }
        String sql = "UPDATE users SET role = 'viewer', status = 'approved' WHERE email = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, emailNorm);
            ps.executeUpdate();
        }
    }

    public void updateDisplayName(long userId, String newName) throws SQLException {
        String sql = "UPDATE users SET name = ? WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, newName.trim());
            ps.setLong(2, userId);
            ps.executeUpdate();
        }
    }

    public void submitAdminRequest(long userId, String note) throws SQLException {
        String sql = "UPDATE users SET status = 'pending', request_note = ? WHERE id = ? AND role <> 'admin'";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, (note == null || note.isBlank()) ? null : note.trim());
            ps.setLong(2, userId);
            ps.executeUpdate();
        }
    }

    public void enableCalendarSync(long userId, String refreshToken) throws SQLException {
        boolean hasToken = refreshToken != null && !refreshToken.isBlank();
        String sql = hasToken
                ? "UPDATE users SET calendar_sync_enabled = 1, google_refresh_token = ? WHERE id = ?"
                : "UPDATE users SET calendar_sync_enabled = 1 WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (hasToken) {
                ps.setString(1, FieldCryptoUtil.encrypt(refreshToken.trim()));
                ps.setLong(2, userId);
            } else {
                ps.setLong(1, userId);
            }
            ps.executeUpdate();
        }
    }

    public void disableCalendarSync(long userId) throws SQLException {
        String sql = "UPDATE users SET calendar_sync_enabled = 0, google_refresh_token = NULL WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.executeUpdate();
        }
    }

    public List<User> findCalendarSubscribers() throws SQLException {
        String sql = "SELECT " + SELECT_COLS
                + " FROM users WHERE calendar_sync_enabled = 1 AND google_refresh_token IS NOT NULL AND google_refresh_token <> ''";
        List<User> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        }
        return list;
    }

    private User mapRow(ResultSet rs) throws SQLException {
        User u = new User();
        u.setId(rs.getLong("id"));
        u.setEmail(rs.getString("email"));
        u.setPasswordHash(rs.getString("password_hash"));
        u.setGoogleSub(rs.getString("google_sub"));
        u.setAvatarUrl(rs.getString("avatar_url"));
        u.setName(rs.getString("name"));
        u.setRole(rs.getString("role"));
        u.setStatus(rs.getString("status"));
        u.setRequestNote(rs.getString("request_note"));
        u.setCalendarSyncEnabled(rs.getBoolean("calendar_sync_enabled"));
        u.setGoogleRefreshToken(FieldCryptoUtil.decrypt(rs.getString("google_refresh_token")));
        u.setCreatedAt(rs.getTimestamp("created_at"));
        u.setUpdatedAt(rs.getTimestamp("updated_at"));
        return u;
    }
}
