package com.routealert.ui.components;

import com.routealert.enums.DisruptionLevel;
import com.routealert.enums.EventType;
import com.routealert.enums.ReportStatus;
import com.vaadin.flow.component.html.Span;

/**
 * Factory for styled status, category, and disruption-severity pill badges.
 */
public final class StatusBadge {

    private StatusBadge() {
    }

    public static Span forStatus(ReportStatus status) {
        Span badge = new Span(status != null ? status.getDisplayName() : "Unknown");
        badge.addClassNames("ra-badge", status != null ? status.getCssClass() : "status-expired");
        return badge;
    }

    public static Span forEventLifecycle(String label, ReportStatus status) {
        Span badge = new Span(label);
        badge.addClassNames("ra-badge", status != null ? status.getCssClass() : "status-approved");
        return badge;
    }

    public static Span forCategory(EventType type) {
        Span badge = new Span(type != null ? type.getShortLabel() : "Disruption");
        badge.addClassNames("ra-badge", type != null ? type.getBadgeCssClass() : "badge-slate");
        return badge;
    }

    public static Span forDisruptionLevel(DisruptionLevel level) {
        Span badge = new Span(level != null ? level.getDisplayName() : "Moderate");
        badge.addClassNames("ra-badge", level != null ? level.getCssClass() : "level-moderate");
        return badge;
    }
}
