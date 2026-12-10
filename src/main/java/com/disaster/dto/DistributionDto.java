package com.disaster.dto;

import com.disaster.models.StockDistribution;

public record DistributionDto(
        String id,
        String warehouseId,
        String warehouseName,
        String itemId,
        String itemName,
        int quantity,
        String recipient,
        String location,
        String distributedBy,
        String note,
        String distributedAt) {

    public static DistributionDto from(StockDistribution d) {
        return new DistributionDto(
                d.getId(), d.getWarehouseId(), d.getWarehouseName(), d.getItemId(), d.getItemName(),
                d.getQuantity(), d.getRecipient(), d.getLocation(), d.getDistributedBy(), d.getNote(),
                d.getDistributedAt() != null ? d.getDistributedAt().toString() : null);
    }
}
