package com.disaster.models;

import java.util.EnumSet;
import java.util.Set;

/**
 * SOS lifecycle. The service enforces these moves; the browser only offers valid ones.
 */
public enum SosStatus {
    SUBMITTED,
    UNDER_REVIEW,
    VERIFIED,
    ASSIGNED,
    ACKNOWLEDGED,
    IN_PROGRESS,
    RESOLVED,
    REJECTED,
    CANCELLED;

    /** States that staff may move a request into. */
    public Set<SosStatus> nextStaffStates() {
        return switch (this) {
            case SUBMITTED -> EnumSet.of(UNDER_REVIEW, VERIFIED, REJECTED, CANCELLED);
            case UNDER_REVIEW -> EnumSet.of(VERIFIED, REJECTED, CANCELLED);
            case VERIFIED -> EnumSet.of(ASSIGNED, REJECTED);
            case ASSIGNED -> EnumSet.of(ACKNOWLEDGED, IN_PROGRESS);
            case ACKNOWLEDGED -> EnumSet.of(IN_PROGRESS);
            case IN_PROGRESS -> EnumSet.of(RESOLVED);
            default -> EnumSet.noneOf(SosStatus.class);
        };
    }

    public boolean isOpen() {
        return this != RESOLVED && this != REJECTED && this != CANCELLED;
    }
}
