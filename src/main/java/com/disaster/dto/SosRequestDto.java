package com.disaster.dto;

import com.disaster.models.SosCategory;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class SosRequestDto {

    @NotNull(message = "Emergency category is required.")
    private SosCategory category;

    @NotBlank(message = "Location is required so a team can find you.")
    @Size(max = 255, message = "Location must not exceed 255 characters.")
    private String location;

    @Size(max = 1000, message = "Description must not exceed 1000 characters.")
    private String description;

    @Min(value = 0, message = "Affected people cannot be negative.")
    private int affectedPeople;

    private Double latitude;
    private Double longitude;

    public SosCategory getCategory() { return category; }
    public void setCategory(SosCategory category) { this.category = category; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public int getAffectedPeople() { return affectedPeople; }
    public void setAffectedPeople(int affectedPeople) { this.affectedPeople = affectedPeople; }
    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }
    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }
}
