package com.disaster.dto;

import com.disaster.models.InventoryItem;

public record InventoryItemDto(
        String id,
        String warehouseId,
        String name,
        String category,
        String categoryLabel,
        String unit,
        int quantity,
        int reorderLevel,
        boolean lowStock,
        String updatedAt) {

    public static InventoryItemDto from(InventoryItem item) {
        return new InventoryItemDto(
                item.getId(), item.getWarehouseId(), item.getName(),
                item.getCategory() != null ? item.getCategory().name() : null,
                item.getCategory() != null ? item.getCategory().getLabel() : null,
                item.getUnit(), item.getQuantity(), item.getReorderLevel(), item.isLowStock(),
                item.getUpdatedAt() != null ? item.getUpdatedAt().toString() : null);
    }
}
