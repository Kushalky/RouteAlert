package com.routealert.enums;

/**
 * Indicates expected traffic disruption severity for a road closure.
 */
public enum DisruptionLevel {
    LOW("Low Impact", 1, "level-low"),
    MODERATE("Moderate Delay", 2, "level-moderate"),
    HIGH("High Congestion", 3, "level-high"),
    SEVERE("Severe / Full Closure", 4, "level-severe");

    private final String displayName;
    private final int severityRank;
    private final String cssClass;

    DisruptionLevel(String displayName, int severityRank, String cssClass) {
        this.displayName = displayName;
        this.severityRank = severityRank;
        this.cssClass = cssClass;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getSeverityRank() {
        return severityRank;
    }

    public String getCssClass() {
        return cssClass;
    }
}
