package com.disaster.models;

/** Public state of a missing-person case. */
public enum MissingPersonStatus {
    MISSING,
    SIGHTED,
    FOUND_SAFE,
    DECEASED,
    CLOSED;

    public boolean isOpen() {
        return this == MISSING || this == SIGHTED;
    }

    /** Cases the public registry may show. */
    public boolean isPublic() {
        return this == MISSING || this == SIGHTED || this == FOUND_SAFE;
    }
}
