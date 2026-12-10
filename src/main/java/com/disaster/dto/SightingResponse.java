package com.disaster.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import com.disaster.models.PersonSighting;

import java.time.format.DateTimeFormatter;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class SightingResponse {

    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private String id;
    private String personId;
    private String location;
    private String description;
    private String seenAt;
    private String state;
    private String createdAt;
    private String reportedBy;

    public static SightingResponse from(PersonSighting s, boolean includeReporter) {
        SightingResponse dto = new SightingResponse();
        dto.id = s.getId();
        dto.personId = s.getPersonId();
        dto.location = s.getLocation();
        dto.description = s.getDescription();
        dto.seenAt = s.getSeenAt() != null ? s.getSeenAt().toString() : null;
        dto.state = s.getState().name();
        dto.createdAt = s.getCreatedAt() != null ? s.getCreatedAt().format(TS) : null;
        dto.reportedBy = includeReporter ? s.getReportedBy() : null;
        return dto;
    }

    public String getId() { return id; }
    public String getPersonId() { return personId; }
    public String getLocation() { return location; }
    public String getDescription() { return description; }
    public String getSeenAt() { return seenAt; }
    public String getState() { return state; }
    public String getCreatedAt() { return createdAt; }
    public String getReportedBy() { return reportedBy; }
}
