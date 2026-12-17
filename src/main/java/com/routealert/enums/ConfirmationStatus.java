package com.routealert.enums;

/**
 * Community feedback states on an approved event.
 */
public enum ConfirmationStatus {
    CONFIRMED("Confirmed Accurate"),
    FLAGGED("Flagged as Incorrect");

    private final String displayName;

    ConfirmationStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
