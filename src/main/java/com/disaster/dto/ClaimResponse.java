package com.disaster.dto;

import com.disaster.models.ReunificationClaim;

import java.time.format.DateTimeFormatter;

public class ClaimResponse {

    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private String id;
    private String personId;
    private String claimant;
    private String relationship;
    private String message;
    private String contactPhone;
    private String state;
    private String createdAt;
    private String decidedBy;
    private String decidedAt;
    private String decisionNote;

    public static ClaimResponse from(ReunificationClaim c) {
        ClaimResponse dto = new ClaimResponse();
        dto.id = c.getId();
        dto.personId = c.getPersonId();
        dto.claimant = c.getClaimant();
        dto.relationship = c.getRelationship();
        dto.message = c.getMessage();
        dto.contactPhone = c.getContactPhone();
        dto.state = c.getState().name();
        dto.createdAt = c.getCreatedAt() != null ? c.getCreatedAt().format(TS) : null;
        dto.decidedBy = c.getDecidedBy();
        dto.decidedAt = c.getDecidedAt() != null ? c.getDecidedAt().format(TS) : null;
        dto.decisionNote = c.getDecisionNote();
        return dto;
    }

    public String getId() { return id; }
    public String getPersonId() { return personId; }
    public String getClaimant() { return claimant; }
    public String getRelationship() { return relationship; }
    public String getMessage() { return message; }
    public String getContactPhone() { return contactPhone; }
    public String getState() { return state; }
    public String getCreatedAt() { return createdAt; }
    public String getDecidedBy() { return decidedBy; }
    public String getDecidedAt() { return decidedAt; }
    public String getDecisionNote() { return decisionNote; }
}
