package com.samarpit.sabha.model;

import com.samarpit.sabha.util.TimeUtil;
import java.io.Serializable;
import java.sql.Timestamp;

public class ActivityLog implements Serializable {
    private static final long serialVersionUID = 1L;

    private long id;
    private String action;
    private String userEmail;
    private String userName;
    private String details;
    private Timestamp createdAt;

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }

    public String getUserEmail() { return userEmail; }
    public void setUserEmail(String userEmail) { this.userEmail = userEmail; }

    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }

    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }

    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }

    public String getDisplayName() {
        if (userName != null && !userName.isBlank()) {
            return userName;
        }
        if (userEmail != null && userEmail.contains("@")) {
            return userEmail.substring(0, userEmail.indexOf('@'));
        }
        return "Unknown";
    }

    public String getInitial() {
        String name = getDisplayName();
        return name.isEmpty() ? "U" : name.substring(0, 1).toUpperCase();
    }

    public String getTimeAgo() {
        return TimeUtil.timeAgo(createdAt);
    }
}
