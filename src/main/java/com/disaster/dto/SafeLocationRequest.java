package com.disaster.dto;

import com.disaster.models.SafeLocation;
import jakarta.validation.constraints.*;

/**
 * Staff create/update payload for a shelter, hospital or safe area.
 * Coordinates are required so the facility can appear on the map and in distance
 * results; a written address alone is not enough.
 */
public class SafeLocationRequest {

    @NotBlank(message = "Name is required.")
    @Size(max = 120, message = "Name must not exceed 120 characters.")
    private String name;

    @NotBlank(message = "Address is required.")
    @Size(max = 255, message = "Address must not exceed 255 characters.")
    private String address;

    @NotNull(message = "Type is required.")
    private SafeLocation.LocationType type;

    @NotNull(message = "Latitude is required.")
    @DecimalMin(value = "-90.0", message = "Latitude must be between -90 and 90.")
    @DecimalMax(value = "90.0", message = "Latitude must be between -90 and 90.")
    private Double latitude;

    @NotNull(message = "Longitude is required.")
    @DecimalMin(value = "-180.0", message = "Longitude must be between -180 and 180.")
    @DecimalMax(value = "180.0", message = "Longitude must be between -180 and 180.")
    private Double longitude;

    @Min(value = 0, message = "Capacity cannot be negative.")
    @Max(value = 1000000, message = "Capacity is too large.")
    private int capacityPersons;

    @Size(max = 30, message = "Contact number must not exceed 30 characters.")
    private String contactNumber;

    private boolean hasWaterSupply;
    private boolean hasMedicalPoint;
    private Boolean active;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public SafeLocation.LocationType getType() { return type; }
    public void setType(SafeLocation.LocationType type) { this.type = type; }

    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }

    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }

    public int getCapacityPersons() { return capacityPersons; }
    public void setCapacityPersons(int capacityPersons) { this.capacityPersons = capacityPersons; }

    public String getContactNumber() { return contactNumber; }
    public void setContactNumber(String contactNumber) { this.contactNumber = contactNumber; }

    public boolean isHasWaterSupply() { return hasWaterSupply; }
    public void setHasWaterSupply(boolean hasWaterSupply) { this.hasWaterSupply = hasWaterSupply; }

    public boolean isHasMedicalPoint() { return hasMedicalPoint; }
    public void setHasMedicalPoint(boolean hasMedicalPoint) { this.hasMedicalPoint = hasMedicalPoint; }

    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }
}
