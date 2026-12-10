package com.disaster.dto;

import com.disaster.models.SosRequest;
import com.disaster.models.SosStatus;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

public class SosResponseDto {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private String id;
    private String username;
    private String category;
    private String categoryLabel;
    private String categoryIcon;
    private String description;
    private String location;
    private double latitude;
    private double longitude;
    private int affectedPeople;
    private String status;
    private String statusNote;
    private String assignedTeamId;
    private String assignedTeamName;
    private String createdAt;
    private String updatedAt;
    private String resolvedAt;
    private List<String> nextStaffStates;
    private boolean open;

    public static SosResponseDto from(SosRequest r) {
        SosResponseDto dto = new SosResponseDto();
        dto.id = r.getId();
        dto.username = r.getUsername();
        dto.category = r.getCategory() != null ? r.getCategory().name() : null;
        dto.categoryLabel = r.getCategory() != null ? r.getCategory().getLabel() : null;
        dto.categoryIcon = r.getCategory() != null ? r.getCategory().getIcon() : null;
        dto.description = r.getDescription();
        dto.location = r.getLocation();
        dto.latitude = r.getLatitude();
        dto.longitude = r.getLongitude();
        dto.affectedPeople = r.getAffectedPeople();
        dto.status = r.getStatus().name();
        dto.statusNote = r.getStatusNote();
        dto.assignedTeamId = r.getAssignedTeamId();
        dto.assignedTeamName = r.getAssignedTeamName();
        dto.createdAt = r.getCreatedAt() != null ? r.getCreatedAt().format(FORMATTER) : null;
        dto.updatedAt = r.getUpdatedAt() != null ? r.getUpdatedAt().format(FORMATTER) : null;
        dto.resolvedAt = r.getResolvedAt() != null ? r.getResolvedAt().format(FORMATTER) : null;
        dto.open = r.getStatus().isOpen();
        dto.nextStaffStates = r.getStatus().nextStaffStates().stream()
                .map(SosStatus::name).sorted().collect(Collectors.toList());
        return dto;
    }

    public String getId() { return id; }
    public String getUsername() { return username; }
    public String getCategory() { return category; }
    public String getCategoryLabel() { return categoryLabel; }
    public String getCategoryIcon() { return categoryIcon; }
    public String getDescription() { return description; }
    public String getLocation() { return location; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public int getAffectedPeople() { return affectedPeople; }
    public String getStatus() { return status; }
    public String getStatusNote() { return statusNote; }
    public String getAssignedTeamId() { return assignedTeamId; }
    public String getAssignedTeamName() { return assignedTeamName; }
    public String getCreatedAt() { return createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public String getResolvedAt() { return resolvedAt; }
    public List<String> getNextStaffStates() { return nextStaffStates; }
    public boolean isOpen() { return open; }
}
