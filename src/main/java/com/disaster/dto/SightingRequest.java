package com.disaster.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public class SightingRequest {

    @NotBlank(message = "Sighting location is required.")
    @Size(max = 255, message = "Location must not exceed 255 characters.")
    private String location;

    @Size(max = 500, message = "Description must not exceed 500 characters.")
    private String description;

    private LocalDate seenAt;

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public LocalDate getSeenAt() { return seenAt; }
    public void setSeenAt(LocalDate seenAt) { this.seenAt = seenAt; }
}
