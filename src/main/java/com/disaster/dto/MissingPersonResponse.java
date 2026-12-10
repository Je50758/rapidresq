package com.disaster.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import com.disaster.models.MissingPerson;

import java.time.format.DateTimeFormatter;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class MissingPersonResponse {

    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private String id;
    private String fullName;
    private Integer age;
    private String gender;
    private String description;
    private String lastSeenLocation;
    private String lastSeenAt;
    private String status;
    private String resolutionNote;
    private String createdAt;
    private String updatedAt;
    private String resolvedAt;
    private String reportedBy;
    private boolean open;

    /**
     * @param includeReporter true only for staff views; public views never expose it.
     */
    public static MissingPersonResponse from(MissingPerson p, boolean includeReporter) {
        MissingPersonResponse dto = new MissingPersonResponse();
        dto.id = p.getId();
        dto.fullName = p.getFullName();
        dto.age = p.getAge();
        dto.gender = p.getGender() != null ? p.getGender().name() : null;
        dto.description = p.getDescription();
        dto.lastSeenLocation = p.getLastSeenLocation();
        dto.lastSeenAt = p.getLastSeenAt() != null ? p.getLastSeenAt().toString() : null;
        dto.status = p.getStatus().name();
        dto.resolutionNote = p.getResolutionNote();
        dto.createdAt = p.getCreatedAt() != null ? p.getCreatedAt().format(TS) : null;
        dto.updatedAt = p.getUpdatedAt() != null ? p.getUpdatedAt().format(TS) : null;
        dto.resolvedAt = p.getResolvedAt() != null ? p.getResolvedAt().format(TS) : null;
        dto.reportedBy = includeReporter ? p.getReportedBy() : null;
        dto.open = p.getStatus().isOpen();
        return dto;
    }

    public String getId() { return id; }
    public String getFullName() { return fullName; }
    public Integer getAge() { return age; }
    public String getGender() { return gender; }
    public String getDescription() { return description; }
    public String getLastSeenLocation() { return lastSeenLocation; }
    public String getLastSeenAt() { return lastSeenAt; }
    public String getStatus() { return status; }
    public String getResolutionNote() { return resolutionNote; }
    public String getCreatedAt() { return createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public String getResolvedAt() { return resolvedAt; }
    public String getReportedBy() { return reportedBy; }
    public boolean isOpen() { return open; }
}
