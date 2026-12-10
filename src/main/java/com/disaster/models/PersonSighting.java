package com.disaster.models;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** A possible sighting of a missing person. Staff verify before public display. */
@Entity
@Table(name = "person_sightings")
public class PersonSighting {

    @Id
    private String id;
    private String personId;
    private String reportedBy;
    private String location;

    @Column(length = 500)
    private String description;
    private LocalDate seenAt;

    @Enumerated(EnumType.STRING)
    private SightingState state;

    private LocalDateTime createdAt;

    public PersonSighting() {
        this.state = SightingState.PENDING;
        this.createdAt = LocalDateTime.now();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getPersonId() { return personId; }
    public void setPersonId(String personId) { this.personId = personId; }
    public String getReportedBy() { return reportedBy; }
    public void setReportedBy(String reportedBy) { this.reportedBy = reportedBy; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public LocalDate getSeenAt() { return seenAt; }
    public void setSeenAt(LocalDate seenAt) { this.seenAt = seenAt; }
    public SightingState getState() { return state; }
    public void setState(SightingState state) { this.state = state; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
