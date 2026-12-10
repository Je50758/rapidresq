package com.disaster.dto;

import jakarta.validation.constraints.Size;

/**
 * Adds or removes stock. A positive delta is a delivery; a negative delta is a
 * correction. Distribution has its own route and records who received the goods.
 */
public class StockAdjustRequest {

    private Integer delta;

    @Size(max = 500, message = "Note must not exceed 500 characters.")
    private String note;

    public Integer getDelta() { return delta; }
    public void setDelta(Integer delta) { this.delta = delta; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}
