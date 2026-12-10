package com.disaster.models;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Per-user notification settings. A missing row means "all alerts on" so new
 * accounts do not need a setup step; the row is created on the first change.
 */
@Entity
@Table(name = "notification_preferences")
public class NotificationPreference {

    @Id
    private String username;

    @Column(name = "in_app_enabled", nullable = false)
    private boolean inAppEnabled = true;

    @Column(name = "desktop_enabled", nullable = false)
    private boolean desktopEnabled = true;

    @Column(name = "incident_alerts", nullable = false)
    private boolean incidentAlerts = true;

    @Column(name = "sos_alerts", nullable = false)
    private boolean sosAlerts = true;

    @Column(name = "missing_person_alerts", nullable = false)
    private boolean missingPersonAlerts = true;

    @Column(name = "min_severity", nullable = false)
    private String minSeverity = "INFO";

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public NotificationPreference() {
    }

    public NotificationPreference(String username) {
        this.username = username != null ? username.trim().toLowerCase() : "";
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username != null ? username.trim().toLowerCase() : "";
    }

    public boolean isInAppEnabled() {
        return inAppEnabled;
    }

    public void setInAppEnabled(boolean inAppEnabled) {
        this.inAppEnabled = inAppEnabled;
    }

    public boolean isDesktopEnabled() {
        return desktopEnabled;
    }

    public void setDesktopEnabled(boolean desktopEnabled) {
        this.desktopEnabled = desktopEnabled;
    }

    public boolean isIncidentAlerts() {
        return incidentAlerts;
    }

    public void setIncidentAlerts(boolean incidentAlerts) {
        this.incidentAlerts = incidentAlerts;
    }

    public boolean isSosAlerts() {
        return sosAlerts;
    }

    public void setSosAlerts(boolean sosAlerts) {
        this.sosAlerts = sosAlerts;
    }

    public boolean isMissingPersonAlerts() {
        return missingPersonAlerts;
    }

    public void setMissingPersonAlerts(boolean missingPersonAlerts) {
        this.missingPersonAlerts = missingPersonAlerts;
    }

    public String getMinSeverity() {
        return minSeverity;
    }

    public void setMinSeverity(String minSeverity) {
        this.minSeverity = minSeverity;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
