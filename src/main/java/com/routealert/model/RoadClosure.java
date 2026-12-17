package com.routealert.model;

import com.routealert.enums.DisruptionLevel;

/**
 * Captures affected road segment details, disruption severity, and alternative route guidance.
 */
public class RoadClosure {

    private Long closureId;
    private Long eventId;
    private String roadName;
    private DisruptionLevel disruptionLevel;
    private String alternativeRoute;
    private String routeDescription;

    public RoadClosure() {
        this.disruptionLevel = DisruptionLevel.MODERATE;
    }

    public RoadClosure(Long closureId, Long eventId, String roadName,
                       DisruptionLevel disruptionLevel, String alternativeRoute, String routeDescription) {
        this.closureId = closureId;
        this.eventId = eventId;
        this.roadName = roadName;
        this.disruptionLevel = disruptionLevel;
        this.alternativeRoute = alternativeRoute;
        this.routeDescription = routeDescription;
    }

    public boolean hasAlternativeRoute() {
        return (alternativeRoute != null && !alternativeRoute.isBlank())
                || (routeDescription != null && !routeDescription.isBlank());
    }

    public Long getClosureId() {
        return closureId;
    }

    public void setClosureId(Long closureId) {
        this.closureId = closureId;
    }

    public Long getEventId() {
        return eventId;
    }

    public void setEventId(Long eventId) {
        this.eventId = eventId;
    }

    public String getRoadName() {
        return roadName;
    }

    public void setRoadName(String roadName) {
        this.roadName = roadName;
    }

    public DisruptionLevel getDisruptionLevel() {
        return disruptionLevel;
    }

    public void setDisruptionLevel(DisruptionLevel disruptionLevel) {
        this.disruptionLevel = disruptionLevel;
    }

    public String getAlternativeRoute() {
        return alternativeRoute;
    }

    public void setAlternativeRoute(String alternativeRoute) {
        this.alternativeRoute = alternativeRoute;
    }

    public String getRouteDescription() {
        return routeDescription;
    }

    public void setRouteDescription(String routeDescription) {
        this.routeDescription = routeDescription;
    }
}
