package com.disaster.dto;

import com.disaster.models.SafeLocation;

/** One shelter, hospital or safe area, with distance when a location is given. */
public record SafeLocationDto(
        String locationId,
        String name,
        String address,
        String type,
        String typeLabel,
        double latitude,
        double longitude,
        int capacityPersons,
        String contactNumber,
        boolean hasWaterSupply,
        boolean hasMedicalPoint,
        boolean active,
        Double distanceKm,
        String createdTimestamp) {

    public static SafeLocationDto from(SafeLocation loc, Double distanceKm) {
        return new SafeLocationDto(
                loc.getLocationId(),
                loc.getName(),
                loc.getAddress(),
                loc.getType() != null ? loc.getType().name() : null,
                loc.getType() != null ? loc.getType().getLabel() : null,
                loc.getLatitude(),
                loc.getLongitude(),
                loc.getCapacityPersons(),
                loc.getContactNumber(),
                loc.isHasWaterSupply(),
                loc.isHasMedicalPoint(),
                loc.isActive(),
                distanceKm != null ? Math.round(distanceKm * 10) / 10.0 : null,
                loc.getCreatedTimestamp() != null ? loc.getCreatedTimestamp().toString() : null);
    }
}
