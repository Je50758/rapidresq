package com.disaster.models;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * One stored alert for one user. The live stream is transient, so this table is
 * the durable history the bell panel can reload after a page refresh.
 */
@Entity
@Table(name = "user_notifications")
public class UserNotification {

    @Id
    private String id;

    @Column(nullable = false)
    private String username;

    @Column(name = "alert_id")
    private String alertId;

    @Column(nullable = false)
    private String type;

    @Column(nullable = false)
    private String category;

    @Column(nullable = false)
    private String title;

    private String message;

    @Column(nullable = false)
    private String severity;

    @Column(name = "reference_id")
    private String referenceId;

    @Column(name = "read_flag", nullable = false)
    private boolean readFlag;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public UserNotification() {
    }

    public UserNotification(String id, String username, String alertId, String type, String category,
                            String title, String message, String severity, String referenceId) {
        this.id = id;
        this.username = username;
        this.alertId = alertId;
        this.type = type;
        this.category = category;
        this.title = title;
        this.message = message;
        this.severity = severity;
        this.referenceId = referenceId;
        this.readFlag = false;
        this.createdAt = LocalDateTime.now();
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getAlertId() {
        return alertId;
    }

    public void setAlertId(String alertId) {
        this.alertId = alertId;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getSeverity() {
        return severity;
    }

    public void setSeverity(String severity) {
        this.severity = severity;
    }

    public String getReferenceId() {
        return referenceId;
    }

    public void setReferenceId(String referenceId) {
        this.referenceId = referenceId;
    }

    public boolean isReadFlag() {
        return readFlag;
    }

    public void setReadFlag(boolean readFlag) {
        this.readFlag = readFlag;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
