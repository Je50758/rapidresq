package com.disaster.models;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * A family reunification claim. Contact details stay private; staff decide and
 * then introduce the two sides.
 */
@Entity
@Table(name = "reunification_claims")
public class ReunificationClaim {

    @Id
    private String id;
    private String personId;
    private String claimant;
    private String relationship;

    @Column(length = 500)
    private String message;
    private String contactPhone;

    @Enumerated(EnumType.STRING)
    private ClaimState state;

    private LocalDateTime createdAt;
    private String decidedBy;
    private LocalDateTime decidedAt;

    @Column(length = 500)
    private String decisionNote;

    public ReunificationClaim() {
        this.state = ClaimState.PENDING;
        this.createdAt = LocalDateTime.now();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getPersonId() { return personId; }
    public void setPersonId(String personId) { this.personId = personId; }
    public String getClaimant() { return claimant; }
    public void setClaimant(String claimant) { this.claimant = claimant; }
    public String getRelationship() { return relationship; }
    public void setRelationship(String relationship) { this.relationship = relationship; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public String getContactPhone() { return contactPhone; }
    public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }
    public ClaimState getState() { return state; }
    public void setState(ClaimState state) { this.state = state; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public String getDecidedBy() { return decidedBy; }
    public void setDecidedBy(String decidedBy) { this.decidedBy = decidedBy; }
    public LocalDateTime getDecidedAt() { return decidedAt; }
    public void setDecidedAt(LocalDateTime decidedAt) { this.decidedAt = decidedAt; }
    public String getDecisionNote() { return decisionNote; }
    public void setDecisionNote(String decisionNote) { this.decisionNote = decisionNote; }
}
