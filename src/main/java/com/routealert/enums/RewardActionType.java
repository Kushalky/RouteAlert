package com.routealert.enums;

/**
 * Defines rewardable community actions and their server-enforced point allocations.
 */
public enum RewardActionType {
    APPROVED_REPORT(50, "Approved Road Disruption Report"),
    CONFIRMED_DISRUPTION(10, "Confirmed Existing Disruption"),
    ROAD_STATUS_UPDATE(15, "Useful Road Status Update"),
    HELPFUL_FEEDBACK(5, "Helpful Community Feedback");

    private final int points;
    private final String displayName;

    RewardActionType(int points, String displayName) {
        this.points = points;
        this.displayName = displayName;
    }

    public int getPoints() {
        return points;
    }

    public String getDisplayName() {
        return displayName;
    }
}
