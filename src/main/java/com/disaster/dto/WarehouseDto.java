package com.disaster.dto;

import com.disaster.models.Warehouse;

public record WarehouseDto(
        String id,
        String name,
        String address,
        double latitude,
        double longitude,
        String contactNumber,
        boolean active,
        int itemCount,
        int lowStockCount,
        String createdAt) {

    public static WarehouseDto from(Warehouse w, int itemCount, int lowStockCount) {
        return new WarehouseDto(
                w.getId(), w.getName(), w.getAddress(), w.getLatitude(), w.getLongitude(),
                w.getContactNumber(), w.isActive(), itemCount, lowStockCount,
                w.getCreatedAt() != null ? w.getCreatedAt().toString() : null);
    }
}
