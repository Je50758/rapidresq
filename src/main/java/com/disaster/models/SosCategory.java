package com.disaster.models;

/** What kind of help a citizen is asking for. */
public enum SosCategory {
    MEDICAL("Medical Assistance", "🩺"),
    RESCUE("Rescue Request", "🛟"),
    EVACUATION("Evacuation", "🚶"),
    FOOD_WATER("Food and Water", "🍚"),
    SHELTER("Shelter Assistance", "🏠"),
    OTHER("Other Emergency", "⚠️");

    private final String label;
    private final String icon;

    SosCategory(String label, String icon) {
        this.label = label;
        this.icon = icon;
    }

    public String getLabel() { return label; }
    public String getIcon() { return icon; }
}
