package com.disaster.dto;

import com.disaster.models.NotificationPreference;

/** Notification settings shown on the bell panel. */
public record NotificationPreferenceDto(
        boolean inAppEnabled,
        boolean desktopEnabled,
        boolean incidentAlerts,
        boolean sosAlerts,
        boolean missingPersonAlerts,
        String minSeverity) {

    public static NotificationPreferenceDto from(NotificationPreference p) {
        return new NotificationPreferenceDto(
                p.isInAppEnabled(),
                p.isDesktopEnabled(),
                p.isIncidentAlerts(),
                p.isSosAlerts(),
                p.isMissingPersonAlerts(),
                p.getMinSeverity());
    }
}
