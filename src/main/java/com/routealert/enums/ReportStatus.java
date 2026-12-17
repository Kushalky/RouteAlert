package com.routealert.enums;

/**
 * Represents the verification and lifecycle status of reports and events.
 */
public enum ReportStatus {
    PENDING("Pending Review", "status-pending", false),
    APPROVED("Approved / Active", "status-approved", true),
    REJECTED("Rejected", "status-rejected", false),
    RESOLVED("Resolved", "status-resolved", true),
    EXPIRED("Expired", "status-expired", false);

    private final String displayName;
    private final String cssClass;
    private final boolean publiclyListable;

    ReportStatus(String displayName, String cssClass, boolean publiclyListable) {
        this.displayName = displayName;
        this.cssClass = cssClass;
        this.publiclyListable = publiclyListable;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getCssClass() {
        return cssClass;
    }

    public boolean isPubliclyListable() {
        return publiclyListable;
    }
}
