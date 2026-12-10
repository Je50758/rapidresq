package com.disaster.models;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** One stock line inside a warehouse. Quantity is in the item's own unit. */
@Entity
@Table(name = "inventory_items")
public class InventoryItem {

    public enum Category {
        FOOD("Food"), WATER("Drinking water"), MEDICINE("Medicine"), SHELTER_KIT("Shelter kit"),
        CLOTHING("Clothing"), HYGIENE("Hygiene"), EQUIPMENT("Equipment"), OTHER("Other");

        private final String label;
        Category(String label) { this.label = label; }
        public String getLabel() { return label; }
    }

    @Id
    private String id;

    @Column(name = "warehouse_id", nullable = false)
    private String warehouseId;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Category category;

    @Column(nullable = false)
    private String unit;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "reorder_level", nullable = false)
    private int reorderLevel;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt = LocalDateTime.now();

    public InventoryItem() {
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getWarehouseId() { return warehouseId; }
    public void setWarehouseId(String warehouseId) { this.warehouseId = warehouseId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public Category getCategory() { return category; }
    public void setCategory(Category category) { this.category = category; }

    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }

    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }

    public int getReorderLevel() { return reorderLevel; }
    public void setReorderLevel(int reorderLevel) { this.reorderLevel = reorderLevel; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public boolean isLowStock() { return quantity <= reorderLevel; }
}
