package com.disaster.dto;

import com.disaster.models.InventoryItem;
import jakarta.validation.constraints.*;

public class InventoryItemRequest {

    @NotBlank(message = "Item name is required.")
    @Size(max = 120, message = "Item name must not exceed 120 characters.")
    private String name;

    @NotNull(message = "Category is required.")
    private InventoryItem.Category category;

    @NotBlank(message = "Unit is required.")
    @Size(max = 50, message = "Unit must not exceed 50 characters.")
    private String unit;

    @Min(value = 0, message = "Quantity cannot be negative.")
    @Max(value = 100000000, message = "Quantity is too large.")
    private int quantity;

    @Min(value = 0, message = "Reorder level cannot be negative.")
    @Max(value = 100000000, message = "Reorder level is too large.")
    private int reorderLevel;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public InventoryItem.Category getCategory() { return category; }
    public void setCategory(InventoryItem.Category category) { this.category = category; }

    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }

    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }

    public int getReorderLevel() { return reorderLevel; }
    public void setReorderLevel(int reorderLevel) { this.reorderLevel = reorderLevel; }
}
