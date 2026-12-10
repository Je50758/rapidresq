package com.disaster.models;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * A missing-person case opened by a citizen or a volunteer.
 *
 * <p>Public views hide the reporter, phone numbers and claim messages. Contact
 * details are shared only through an approved reunification claim, handled by staff.</p>
 */
@Entity
@Table(name = "missing_persons")
public class MissingPerson {

    @Id
    private String id;

    private String reportedBy;
    private String fullName;
    private Integer age;

    @Enumerated(EnumType.STRING)
    private Gender gender;

    @Column(length = 1000)
    private String description;

    private String lastSeenLocation;
    private LocalDate lastSeenAt;

    @Enumerated(EnumType.STRING)
    private MissingPersonStatus status;

    @Column(length = 500)
    private String resolutionNote;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime resolvedAt;

    public MissingPerson() {
        this.status = MissingPersonStatus.MISSING;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = this.createdAt;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getReportedBy() { return reportedBy; }
    public void setReportedBy(String reportedBy) { this.reportedBy = reportedBy; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public Integer getAge() { return age; }
    public void setAge(Integer age) { this.age = age; }
    public Gender getGender() { return gender; }
    public void setGender(Gender gender) { this.gender = gender; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getLastSeenLocation() { return lastSeenLocation; }
    public void setLastSeenLocation(String lastSeenLocation) { this.lastSeenLocation = lastSeenLocation; }
    public LocalDate getLastSeenAt() { return lastSeenAt; }
    public void setLastSeenAt(LocalDate lastSeenAt) { this.lastSeenAt = lastSeenAt; }
    public MissingPersonStatus getStatus() { return status; }
    public void setStatus(MissingPersonStatus status) { this.status = status; }
    public String getResolutionNote() { return resolutionNote; }
    public void setResolutionNote(String resolutionNote) { this.resolutionNote = resolutionNote; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public LocalDateTime getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(LocalDateTime resolvedAt) { this.resolvedAt = resolvedAt; }
}
