package com.disaster.dto;

import com.disaster.models.Incident;

/**
 * Public-safe incident summary for list, paging and map views.
 * No reporter identity or internal entity graph is exposed.
 */
public class IncidentSummaryDto {

    private String id;
    private String disasterType;
    private String severity;
    private String status;
    private String location;
    private double latitude;
    private double longitude;
    private boolean gpsExact;
    private int injuredCount;
    private int reportCount;
    private double priority;
    private String reportedAt;
    private String description;
    private String assignedTeamId;
    private int aiScore;
    private String aiVerdict;

    public static IncidentSummaryDto from(Incident incident, double latitude, double longitude,
                                          boolean gpsExact, int aiScore, String aiVerdict) {
        IncidentSummaryDto dto = new IncidentSummaryDto();
        dto.id = incident.getId();
        dto.disasterType = incident.getDisasterType().name();
        dto.severity = incident.getSeverity() != null ? incident.getSeverity().name() : "LOW";
        dto.status = incident.getStatus().name();
        dto.location = incident.getLocation();
        dto.latitude = latitude;
        dto.longitude = longitude;
        dto.gpsExact = gpsExact;
        dto.injuredCount = incident.getInjuredCount();
        dto.reportCount = incident.getReportCount();
        dto.priority = Math.round(incident.getPriority() * 10) / 10.0;
        dto.reportedAt = incident.getFormattedTimestamp();
        dto.description = incident.getDescription();
        dto.assignedTeamId = incident.getAssignedTeamId();
        dto.aiScore = aiScore;
        dto.aiVerdict = aiVerdict;
        return dto;
    }

    public String getId() { return id; }
    public String getDisasterType() { return disasterType; }
    public String getSeverity() { return severity; }
    public String getStatus() { return status; }
    public String getLocation() { return location; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public boolean isGpsExact() { return gpsExact; }
    public int getInjuredCount() { return injuredCount; }
    public int getReportCount() { return reportCount; }
    public double getPriority() { return priority; }
    public String getReportedAt() { return reportedAt; }
    public String getDescription() { return description; }
    public String getAssignedTeamId() { return assignedTeamId; }
    public int getAiScore() { return aiScore; }
    public String getAiVerdict() { return aiVerdict; }
}
