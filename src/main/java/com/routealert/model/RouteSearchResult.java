package com.routealert.model;

import java.util.List;

/**
 * Encapsulates the result of a Source-to-Destination route disruption check.
 */
public class RouteSearchResult {

    public enum Status {
        DISRUPTIONS_FOUND,
        NO_DISRUPTIONS_FOUND,
        UNABLE_TO_DETERMINE_ROUTE
    }

    public record LatLng(double lat, double lng) {
    }

    public record MatchedDisruption(Event event, double distanceFromRouteKm) {
    }

    private final Status status;
    private final String sourceLabel;
    private final String destinationLabel;
    private final LatLng sourcePoint;
    private final LatLng destinationPoint;
    private final List<LatLng> routeGeometry;
    private final double routeDistanceKm;
    private final int estimatedTravelMinutes;
    private final boolean corridorApproximation;
    private final String message;
    private final List<MatchedDisruption> matchedDisruptions;
    private List<LatLng> alternativeRouteGeometry = List.of();
    private double alternativeDistanceKm;
    private int alternativeEstimatedMinutes;
    private String alternativeSummary;
    private boolean alternativeCalculated;

    public RouteSearchResult(Status status,
                             String sourceLabel,
                             String destinationLabel,
                             LatLng sourcePoint,
                             LatLng destinationPoint,
                             List<LatLng> routeGeometry,
                             double routeDistanceKm,
                             int estimatedTravelMinutes,
                             boolean corridorApproximation,
                             String message,
                             List<MatchedDisruption> matchedDisruptions) {
        this.status = status;
        this.sourceLabel = sourceLabel;
        this.destinationLabel = destinationLabel;
        this.sourcePoint = sourcePoint;
        this.destinationPoint = destinationPoint;
        this.routeGeometry = routeGeometry != null ? routeGeometry : List.of();
        this.routeDistanceKm = routeDistanceKm;
        this.estimatedTravelMinutes = estimatedTravelMinutes;
        this.corridorApproximation = corridorApproximation;
        this.message = message;
        this.matchedDisruptions = matchedDisruptions != null ? matchedDisruptions : List.of();
    }

    public static RouteSearchResult unableToDetermine(String message) {
        return new RouteSearchResult(
                Status.UNABLE_TO_DETERMINE_ROUTE,
                null, null, null, null,
                List.of(), 0.0, 0, false,
                message,
                List.of()
        );
    }

    public Status getStatus() {
        return status;
    }

    public String getSourceLabel() {
        return sourceLabel;
    }

    public String getDestinationLabel() {
        return destinationLabel;
    }

    public LatLng getSourcePoint() {
        return sourcePoint;
    }

    public LatLng getDestinationPoint() {
        return destinationPoint;
    }

    public List<LatLng> getRouteGeometry() {
        return routeGeometry;
    }

    public double getRouteDistanceKm() {
        return routeDistanceKm;
    }

    public int getEstimatedTravelMinutes() {
        return estimatedTravelMinutes;
    }

    public boolean isCorridorApproximation() {
        return corridorApproximation;
    }

    public String getMessage() {
        return message;
    }

    public List<MatchedDisruption> getMatchedDisruptions() {
        return matchedDisruptions;
    }

    public List<LatLng> getAlternativeRouteGeometry() {
        return alternativeRouteGeometry;
    }

    public double getAlternativeDistanceKm() {
        return alternativeDistanceKm;
    }

    public int getAlternativeEstimatedMinutes() {
        return alternativeEstimatedMinutes;
    }

    public String getAlternativeSummary() {
        return alternativeSummary;
    }

    public boolean isAlternativeCalculated() {
        return alternativeCalculated;
    }

    public boolean hasAlternativeRoute() {
        return alternativeCalculated && alternativeRouteGeometry != null && alternativeRouteGeometry.size() >= 2;
    }

    public double getAdditionalDistanceKm() {
        return alternativeCalculated ? (alternativeDistanceKm - routeDistanceKm) : 0.0;
    }

    public int getAdditionalTravelMinutes() {
        return alternativeCalculated ? (alternativeEstimatedMinutes - estimatedTravelMinutes) : 0;
    }

    public void attachAlternativeRoute(List<LatLng> geometry,
                                       double distanceKm,
                                       int estimatedMinutes,
                                       String summary) {
        this.alternativeRouteGeometry = geometry != null ? geometry : List.of();
        this.alternativeDistanceKm = distanceKm;
        this.alternativeEstimatedMinutes = estimatedMinutes;
        this.alternativeSummary = summary;
        this.alternativeCalculated = geometry != null && geometry.size() >= 2;
    }
}
