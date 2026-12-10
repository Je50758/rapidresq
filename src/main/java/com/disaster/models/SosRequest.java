package com.disaster.models;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * A citizen request for help. Separate from incidents: an SOS is one person's
 * appeal for assistance, while an incident is a shared emergency event.
 *
 * <p>This is an internal RapidResQ request. It does not contact real emergency
 * services unless a verified integration exists.</p>
 */
@Entity
@Table(name = "sos_requests")
public class SosRequest {

    @Id
    private String id;

    private String username;

    @Enumerated(EnumType.STRING)
    private SosCategory category;

    @Column(length = 1000)
    private String description;

    private String location;
    private double latitude;
    private double longitude;
    private int affectedPeople;

    @Enumerated(EnumType.STRING)
    private SosStatus status;

    @Column(length = 500)
    private String statusNote;

    private String assignedTeamId;
    private String assignedTeamName;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime resolvedAt;

    public SosRequest() {
        this.status = SosStatus.SUBMITTED;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = this.createdAt;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public SosCategory getCategory() { return category; }
    public void setCategory(SosCategory category) { this.category = category; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public double getLatitude() { return latitude; }
    public void setLatitude(double latitude) { this.latitude = latitude; }
    public double getLongitude() { return longitude; }
    public void setLongitude(double longitude) { this.longitude = longitude; }
    public int getAffectedPeople() { return affectedPeople; }
    public void setAffectedPeople(int affectedPeople) { this.affectedPeople = Math.max(0, affectedPeople); }
    public SosStatus getStatus() { return status; }
    public void setStatus(SosStatus status) { this.status = status; }
    public String getStatusNote() { return statusNote; }
    public void setStatusNote(String statusNote) { this.statusNote = statusNote; }
    public String getAssignedTeamId() { return assignedTeamId; }
    public void setAssignedTeamId(String assignedTeamId) { this.assignedTeamId = assignedTeamId; }
    public String getAssignedTeamName() { return assignedTeamName; }
    public void setAssignedTeamName(String assignedTeamName) { this.assignedTeamName = assignedTeamName; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public LocalDateTime getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(LocalDateTime resolvedAt) { this.resolvedAt = resolvedAt; }
}
