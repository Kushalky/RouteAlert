package com.routealert.enums;

/**
 * Categorizes public events and road disruptions with UI badge styling and Leaflet marker colors.
 */
public enum EventType {
    RELIGIOUS_PROCESSION("Religious Processions & Festivals", "#7c3aed", "badge-purple", "Procession / Festival"),
    POLITICAL_RALLY("Political Rallies", "#dc2626", "badge-red", "Political Rally"),
    PUBLIC_GATHERING("Public Gatherings", "#2563eb", "badge-blue", "Public Gathering"),
    ROAD_CONSTRUCTION("Road Construction", "#ea580c", "badge-orange", "Construction"),
    ROAD_REPAIRS("Road Repairs", "#d97706", "badge-amber", "Road Repairs"),
    ACCIDENT_EMERGENCY("Accidents & Emergencies", "#b91c1c", "badge-crimson", "Accident / Emergency"),
    PARADE_CULTURAL("Parades & Cultural Events", "#0d9488", "badge-teal", "Parade / Cultural"),
    OTHER_DISRUPTION("Other Disruptions", "#475569", "badge-slate", "Other Disruption");

    private final String displayName;
    private final String markerColor;
    private final String badgeCssClass;
    private final String shortLabel;

    EventType(String displayName, String markerColor, String badgeCssClass, String shortLabel) {
        this.displayName = displayName;
        this.markerColor = markerColor;
        this.badgeCssClass = badgeCssClass;
        this.shortLabel = shortLabel;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getMarkerColor() {
        return markerColor;
    }

    public String getBadgeCssClass() {
        return badgeCssClass;
    }

    public String getShortLabel() {
        return shortLabel;
    }
}
