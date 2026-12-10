package com.disaster.dto;

import jakarta.validation.constraints.*;

public class DistributionRequest {

    @NotBlank(message = "Stock item is required.")
    private String itemId;

    @Min(value = 1, message = "Quantity must be at least 1.")
    @Max(value = 100000000, message = "Quantity is too large.")
    private int quantity;

    @NotBlank(message = "Recipient is required so the goods can be traced.")
    @Size(max = 120, message = "Recipient must not exceed 120 characters.")
    private String recipient;

    @Size(max = 255, message = "Location must not exceed 255 characters.")
    private String location;

    @Size(max = 500, message = "Note must not exceed 500 characters.")
    private String note;

    public String getItemId() { return itemId; }
    public void setItemId(String itemId) { this.itemId = itemId; }

    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }

    public String getRecipient() { return recipient; }
    public void setRecipient(String recipient) { this.recipient = recipient; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}
