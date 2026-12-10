package com.disaster.dto;

import com.disaster.models.UserNotification;

/** One row of a user's notification history. */
public record NotificationDto(
        String id,
        String type,
        String category,
        String title,
        String message,
        String severity,
        String referenceId,
        boolean read,
        String createdAt) {

    public static NotificationDto from(UserNotification n) {
        return new NotificationDto(
                n.getId(),
                n.getType(),
                n.getCategory(),
                n.getTitle(),
                n.getMessage(),
                n.getSeverity(),
                n.getReferenceId(),
                n.isReadFlag(),
                n.getCreatedAt() != null ? n.getCreatedAt().toString() : null);
    }
}
