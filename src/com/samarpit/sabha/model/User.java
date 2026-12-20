package com.samarpit.sabha.model;

import java.io.Serializable;
import java.sql.Timestamp;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class User implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter JOINED_FMT =
            DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH).withZone(ZoneId.of("Asia/Kolkata"));

    private long id;
    private String email;
    private String passwordHash;
    private String googleSub;
    private String avatarUrl;
    private String name;
    private String role;   // "admin" or "viewer"
    private String status; // "approved" or "pending"
    private String requestNote;
    private boolean calendarSyncEnabled;
    private String googleRefreshToken;
    private Timestamp createdAt;
    private Timestamp updatedAt;

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public String getGoogleSub() { return googleSub; }
    public void setGoogleSub(String googleSub) { this.googleSub = googleSub; }

    public String getAvatarUrl() { return avatarUrl; }
    public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getRequestNote() { return requestNote; }
    public void setRequestNote(String requestNote) { this.requestNote = requestNote; }

    public boolean isCalendarSyncEnabled() { return calendarSyncEnabled; }
    public void setCalendarSyncEnabled(boolean calendarSyncEnabled) { this.calendarSyncEnabled = calendarSyncEnabled; }

    public String getGoogleRefreshToken() { return googleRefreshToken; }
    public void setGoogleRefreshToken(String googleRefreshToken) { this.googleRefreshToken = googleRefreshToken; }

    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }

    public Timestamp getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Timestamp updatedAt) { this.updatedAt = updatedAt; }

    public boolean isAdmin() {
        return "admin".equalsIgnoreCase(role) && "approved".equalsIgnoreCase(status);
    }

    public boolean isPending() {
        return !isAdmin() && "pending".equalsIgnoreCase(status);
    }

    public String getInitial() {
        String base = (name != null && !name.isBlank()) ? name : email;
        return (base != null && !base.isBlank()) ? base.substring(0, 1).toUpperCase() : "U";
    }

    public boolean isGoogleLinked() {
        return googleSub != null && !googleSub.isBlank();
    }

    public String getJoinedFormatted() {
        return createdAt != null ? JOINED_FMT.format(createdAt.toInstant()) : "Recently";
    }
}
