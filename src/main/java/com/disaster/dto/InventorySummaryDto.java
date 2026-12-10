package com.disaster.dto;

import java.util.Map;

/** Totals for the inventory page. Units are summed across different item units. */
public record InventorySummaryDto(
        int warehouseCount,
        int activeWarehouseCount,
        int itemCount,
        long totalUnits,
        int lowStockCount,
        long totalDistributedUnits,
        Map<String, Long> unitsByCategory) {
}
