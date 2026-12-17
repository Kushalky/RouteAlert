package com.routealert.ui.components;

import com.routealert.model.Event;
import com.routealert.model.RouteSearchResult;
import com.routealert.ui.views.EventDetailsView;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.ClientCallable;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Div;
import elemental.json.Json;
import elemental.json.JsonArray;
import elemental.json.JsonObject;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;

/**
 * Vaadin wrapper component around Leaflet.js + OpenStreetMap (`scripts/map.js`).
 * Supports full-bleed map mode, route polyline rendering with matched disruption pins,
 * multiple tile layers (Clean/Roadmap/Satellite), geolocation centering, and coordinate picking.
 */
public class LeafletMapComponent extends Div {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");

    private final String mapContainerId;
    private final double initialLat;
    private final double initialLng;
    private final int initialZoom;
    private final boolean pickerMode;

    private List<Event> pendingMarkers;
    private boolean fitBoundsOnUpdate = true;
    private Long pendingFocusEventId;
    private RouteSearchResult pendingRouteResult;
    private BiConsumer<Double, Double> coordinatePickListener;

    public LeafletMapComponent(double initialLat, double initialLng, int initialZoom, boolean pickerMode) {
        this.mapContainerId = "ra-map-" + UUID.randomUUID().toString().replace("-", "");
        this.initialLat = initialLat;
        this.initialLng = initialLng;
        this.initialZoom = initialZoom;
        this.pickerMode = pickerMode;

        setId(mapContainerId);
        addClassName(pickerMode ? "ra-map-box-compact" : "ra-map-box");
    }

    public void enableFullViewportMode() {
        removeClassName("ra-map-box");
        addClassName("ra-gmaps-canvas");
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        getElement().executeJs(
                "window.RouteAlertMap && window.RouteAlertMap.init($0, $1, $2, $3, $4)",
                mapContainerId, initialLat, initialLng, initialZoom, pickerMode
        );
        if (pendingRouteResult != null) {
            pushRouteToClient(pendingRouteResult);
        } else if (pendingMarkers != null) {
            pushMarkersToClient(pendingMarkers, fitBoundsOnUpdate, pendingFocusEventId);
        }
    }

    public void setMarkers(List<Event> events, boolean fitBounds) {
        setMarkers(events, fitBounds, null);
    }

    public void setMarkers(List<Event> events, boolean fitBounds, Long focusEventId) {
        this.pendingRouteResult = null;
        this.pendingMarkers = events;
        this.fitBoundsOnUpdate = fitBounds;
        this.pendingFocusEventId = focusEventId;
        if (isAttached()) {
            pushMarkersToClient(events, fitBounds, focusEventId);
        }
    }

    public void showRoute(RouteSearchResult result) {
        this.pendingMarkers = null;
        this.pendingRouteResult = result;
        if (isAttached()) {
            pushRouteToClient(result);
        }
    }

    public void clearRoute() {
        this.pendingRouteResult = null;
        if (isAttached()) {
            getElement().executeJs("window.RouteAlertMap && window.RouteAlertMap.clearRoute($0)", mapContainerId);
        }
    }

    public void focusCoordinates(double lat, double lng, int zoom) {
        if (isAttached()) {
            getElement().executeJs(
                    "window.RouteAlertMap && window.RouteAlertMap.focusLocation($0, $1, $2, $3)",
                    mapContainerId, lat, lng, zoom
            );
        }
    }

    public void setMapStyle(String styleKey) {
        if (isAttached()) {
            getElement().executeJs(
                    "window.RouteAlertMap && window.RouteAlertMap.setMapStyle($0, $1)",
                    mapContainerId, styleKey
            );
        }
    }

    public void locateUser() {
        if (isAttached()) {
            getElement().executeJs(
                    "window.RouteAlertMap && window.RouteAlertMap.locateUser($0)",
                    mapContainerId
            );
        }
    }

    public void setCoordinatePickListener(BiConsumer<Double, Double> coordinatePickListener) {
        this.coordinatePickListener = coordinatePickListener;
    }

    @ClientCallable
    public void onCoordinatePicked(double lat, double lng) {
        if (coordinatePickListener != null) {
            coordinatePickListener.accept(lat, lng);
        }
    }

    @ClientCallable
    public void openEventDetails(int eventId) {
        UI.getCurrent().navigate(EventDetailsView.class, (long) eventId);
    }

    private void pushMarkersToClient(List<Event> events, boolean fitBounds, Long focusEventId) {
        JsonArray arr = toEventJsonArray(events);
        if (focusEventId != null) {
            getElement().executeJs(
                    "window.RouteAlertMap && window.RouteAlertMap.setMarkers($0, $1, $2, $3)",
                    mapContainerId, arr.toJson(), fitBounds, focusEventId.intValue()
            );
        } else {
            getElement().executeJs(
                    "window.RouteAlertMap && window.RouteAlertMap.setMarkers($0, $1, $2)",
                    mapContainerId, arr.toJson(), fitBounds
            );
        }
    }

    private void pushRouteToClient(RouteSearchResult result) {
        if (result == null || result.getRouteGeometry().size() < 2) {
            clearRoute();
            return;
        }
        JsonObject root = Json.createObject();
        root.put("sourceLabel", safe(result.getSourceLabel()));
        root.put("destinationLabel", safe(result.getDestinationLabel()));

        JsonArray pts = Json.createArray();
        for (int i = 0; i < result.getRouteGeometry().size(); i++) {
            RouteSearchResult.LatLng pt = result.getRouteGeometry().get(i);
            JsonObject pObj = Json.createObject();
            pObj.put("lat", pt.lat());
            pObj.put("lng", pt.lng());
            pts.set(i, pObj);
        }
        root.put("points", pts);

        if (result.hasAlternativeRoute()) {
            JsonArray altPts = Json.createArray();
            for (int i = 0; i < result.getAlternativeRouteGeometry().size(); i++) {
                RouteSearchResult.LatLng pt = result.getAlternativeRouteGeometry().get(i);
                JsonObject pObj = Json.createObject();
                pObj.put("lat", pt.lat());
                pObj.put("lng", pt.lng());
                altPts.set(i, pObj);
            }
            root.put("alternativePoints", altPts);
            root.put("alternativeSummary", safe(result.getAlternativeSummary()));
        }

        List<Event> matchedEvents = result.getMatchedDisruptions().stream()
                .map(RouteSearchResult.MatchedDisruption::event)
                .toList();
        root.put("disruptions", toEventJsonArray(matchedEvents));

        getElement().executeJs(
                "window.RouteAlertMap && window.RouteAlertMap.drawRoute($0, $1)",
                mapContainerId, root.toJson()
        );
    }

    private JsonArray toEventJsonArray(List<Event> events) {
        JsonArray arr = Json.createArray();
        if (events != null) {
            int i = 0;
            for (Event ev : events) {
                JsonObject obj = Json.createObject();
                obj.put("eventId", ev.getEventId());
                obj.put("title", safe(ev.getTitle()));
                obj.put("categoryLabel", ev.getCategory() != null ? ev.getCategory().getShortLabel() : "Disruption");
                obj.put("markerColor", ev.getCategory() != null ? ev.getCategory().getMarkerColor() : "#2563eb");
                obj.put("locationName", safe(ev.getLocationName()));
                obj.put("roadName", ev.getRoadClosure() != null ? safe(ev.getRoadClosure().getRoadName()) : "N/A");
                obj.put("latitude", ev.getLatitude());
                obj.put("longitude", ev.getLongitude());
                obj.put("lifecycleLabel", safe(ev.getLifecycleLabel()));
                obj.put("updatedAt", ev.getUpdatedAt() != null ? ev.getUpdatedAt().format(TIME_FMT) : "Recently");
                arr.set(i++, obj);
            }
        }
        return arr;
    }

    private String safe(String val) {
        return val != null ? val : "";
    }
}
