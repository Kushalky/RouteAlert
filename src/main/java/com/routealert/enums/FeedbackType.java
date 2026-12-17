package com.routealert.enums;

/**
 * Categorizes the four feedback channels supported in RouteAlert.
 */
public enum FeedbackType {
    GENERAL("General Feedback"),
    ROUTE("Route Feedback"),
    DISRUPTION("Disruption Feedback"),
    AI_ASSISTANT("AI Assistant Feedback");

    private final String displayName;

    FeedbackType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
