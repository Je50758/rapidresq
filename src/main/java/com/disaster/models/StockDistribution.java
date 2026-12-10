package com.disaster.models;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * A record of stock handed to people. Names are copied into the row so the
 * history still reads correctly after a stock line or warehouse is renamed.
 */
@Entity
@Table(name = "stock_distributions")
public class StockDistribution {

    @Id
    private String id;

    @Column(name = "warehouse_id", nullable = false)
    private String warehouseId;

    @Column(name = "item_id", nullable = false)
    private String itemId;

    @Column(name = "item_name", nullable = false)
    private String itemName;

    @Column(name = "warehouse_name", nullable = false)
    private String warehouseName;

    @Column(nullable = false)
    private int quantity;

    @Column(nullable = false)
    private String recipient;

    private String location;

    @Column(name = "distributed_by", nullable = false)
    private String distributedBy;

    private String note;

    @Column(name = "distributed_at", nullable = false)
    private LocalDateTime distributedAt = LocalDateTime.now();

    public StockDistribution() {
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getWarehouseId() { return warehouseId; }
    public void setWarehouseId(String warehouseId) { this.warehouseId = warehouseId; }

    public String getItemId() { return itemId; }
    public void setItemId(String itemId) { this.itemId = itemId; }

    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }

    public String getWarehouseName() { return warehouseName; }
    public void setWarehouseName(String warehouseName) { this.warehouseName = warehouseName; }

    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }

    public String getRecipient() { return recipient; }
    public void setRecipient(String recipient) { this.recipient = recipient; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }

    public String getDistributedBy() { return distributedBy; }
    public void setDistributedBy(String distributedBy) { this.distributedBy = distributedBy; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }

    public LocalDateTime getDistributedAt() { return distributedAt; }
    public void setDistributedAt(LocalDateTime distributedAt) { this.distributedAt = distributedAt; }
}
