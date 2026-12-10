package com.disaster.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class ClaimRequest {

    @NotBlank(message = "Relationship is required.")
    @Size(max = 120, message = "Relationship must not exceed 120 characters.")
    private String relationship;

    @Size(max = 500, message = "Message must not exceed 500 characters.")
    private String message;

    @NotBlank(message = "A contact phone is required so staff can reach you.")
    @Size(max = 40, message = "Phone number is too long.")
    private String contactPhone;

    public String getRelationship() { return relationship; }
    public void setRelationship(String relationship) { this.relationship = relationship; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public String getContactPhone() { return contactPhone; }
    public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }
}
