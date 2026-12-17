package com.routealert.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.routealert.enums.EventType;
import com.routealert.enums.ReportStatus;
import com.routealert.model.Event;
import com.routealert.model.RouteSearchResult;
import com.routealert.model.RouteSearchResult.LatLng;
import com.routealert.model.RouteSearchResult.MatchedDisruption;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies geographic route-corridor filtering and invalid-route handling in {@link RouteSearchService}.
 */
class RouteSearchServiceTest {

    private final RouteSearchService service = new RouteSearchService(
            null,
            new EventService(null, null, null, null, null, new ManualRouteSuggestionService()),
            new ObjectMapper()
    );

    @Test
    void filtersDisruptionsByGeographicProximityToRoutePolyline() {
        // Route from Majestic (12.9767, 77.5713) -> Hebbal (13.0358, 77.5970)
        List<LatLng> route = List.of(
                new LatLng(12.9767, 77.5713),
                new LatLng(13.0050, 77.5840),
                new LatLng(13.0358, 77.5970)
        );

        Event onRoute = new Event();
        onRoute.setEventId(1L);
        onRoute.setTitle("Hebbal Ramp Breakdown");
        onRoute.setCategory(EventType.ACCIDENT_EMERGENCY);
        onRoute.setStatus(ReportStatus.APPROVED);
        onRoute.setLatitude(13.0358);
        onRoute.setLongitude(77.5970);

        Event farAway = new Event();
        farAway.setEventId(2L);
        farAway.setTitle("Silk Board Construction");
        farAway.setCategory(EventType.ROAD_CONSTRUCTION);
        farAway.setStatus(ReportStatus.APPROVED);
        farAway.setLatitude(12.9177);
        farAway.setLongitude(77.6238);

        List<MatchedDisruption> matches = service.findDisruptionsAlongRoute(route, List.of(onRoute, farAway));
        assertEquals(1, matches.size());
        assertEquals(1L, matches.get(0).event().getEventId());
        assertTrue(matches.get(0).distanceFromRouteKm() <= 0.55);
    }

    @Test
    void rejectsBlankOrIdenticalSourceAndDestination() {
        RouteSearchResult blankResult = service.searchRoute("", "Hebbal");
        assertEquals(RouteSearchResult.Status.UNABLE_TO_DETERMINE_ROUTE, blankResult.getStatus());

        RouteSearchResult sameResult = service.searchRoute("MG Road", "MG Road");
        assertEquals(RouteSearchResult.Status.UNABLE_TO_DETERMINE_ROUTE, sameResult.getStatus());
    }
}
