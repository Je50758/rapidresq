package com.disaster.dto;

/**
 * Partial settings update. A null field keeps the current value, so the page can
 * send only the switch the user flipped.
 */
public record NotificationPreferenceUpdateRequest(
        Boolean inAppEnabled,
        Boolean desktopEnabled,
        Boolean incidentAlerts,
        Boolean sosAlerts,
        Boolean missingPersonAlerts,
        String minSeverity) {
}
