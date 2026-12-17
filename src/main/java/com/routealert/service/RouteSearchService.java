package com.routealert.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.routealert.dao.EventDAO;
import com.routealert.model.Event;
import com.routealert.model.RouteSearchResult;
import com.routealert.model.RouteSearchResult.LatLng;
import com.routealert.model.RouteSearchResult.MatchedDisruption;
import com.routealert.model.RouteSearchResult.Status;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Resolves Source and Destination locations, obtains driving route geometry (via OSRM with
 * corridor fallback), and geographically evaluates APPROVED disruptions stored in MySQL against
 * the route polyline using perpendicular point-to-segment distance calculations.
 */
@Service
public class RouteSearchService {

    private static final Logger log = LoggerFactory.getLogger(RouteSearchService.class);

    /**
     * Maximum perpendicular distance (in km) from the route geometry for a disruption to be considered
     * geographically relevant to the searched route.
     */
    private static final double ROUTE_CORRIDOR_THRESHOLD_KM = 0.55;

    private static final Pattern COORD_PATTERN =
            Pattern.compile("^\\s*(-?\\d+(?:\\.\\d+)?)\\s*,\\s*(-?\\d+(?:\\.\\d+)?)\\s*$");

    /**
     * Common city landmarks for rapid local autocomplete and offline resilience,
     * paired with live OpenStreetMap Nominatim geocoding for arbitrary addresses.
     */
    private static final Map<String, LatLng> KNOWN_LANDMARKS = Map.ofEntries(
            Map.entry("majestic", new LatLng(12.9767, 77.5713)),
            Map.entry("kempegowda bus station", new LatLng(12.9767, 77.5713)),
            Map.entry("mg road", new LatLng(12.9756, 77.6066)),
            Map.entry("brigade road", new LatLng(12.9718, 77.6074)),
            Map.entry("silk board", new LatLng(12.9177, 77.6238)),
            Map.entry("indiranagar", new LatLng(12.9784, 77.6408)),
            Map.entry("hebbal", new LatLng(13.0358, 77.5970)),
            Map.entry("malleshwaram", new LatLng(13.0031, 77.5643)),
            Map.entry("koramangala", new LatLng(12.9352, 77.6245)),
            Map.entry("jayanagar", new LatLng(12.9299, 77.5838)),
            Map.entry("town hall", new LatLng(12.9634, 77.5855)),
            Map.entry("electronic city", new LatLng(12.8452, 77.6602)),
            Map.entry("whitefield", new LatLng(12.9698, 77.7500)),
            Map.entry("kr puram", new LatLng(13.0012, 77.6957)),
            Map.entry("yeshwanthpur", new LatLng(13.0285, 77.5409)),
            Map.entry("banashankari", new LatLng(12.9255, 77.5468)),
            Map.entry("marathahalli", new LatLng(12.9591, 77.6974)),
            Map.entry("btm layout", new LatLng(12.9166, 77.6101)),
            Map.entry("hsr layout", new LatLng(12.9121, 77.6446)),
            Map.entry("cubbon park", new LatLng(12.9764, 77.5929)),
            Map.entry("kempegowda international airport", new LatLng(13.1986, 77.7066)),
            Map.entry("bengaluru", new LatLng(12.9716, 77.5946)),
            Map.entry("bangalore", new LatLng(12.9716, 77.5946)),
            Map.entry("mysuru", new LatLng(12.2958, 76.6394)),
            Map.entry("mysore", new LatLng(12.2958, 76.6394))
    );

    private final EventDAO eventDAO;
    private final EventService eventService;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public RouteSearchService(EventDAO eventDAO, EventService eventService, ObjectMapper objectMapper) {
        this.eventDAO = eventDAO;
        this.eventService = eventService;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    public List<String> getSuggestedLocations() {
        List<String> suggestions = new ArrayList<>();
        suggestions.add("Malleshwaram 8th Cross, Bengaluru");
        suggestions.add("Hebbal Flyover, Bengaluru");
        suggestions.add("Silk Board Junction, Bengaluru");
        suggestions.add("Indiranagar 100 Feet Road, Bengaluru");
        suggestions.add("MG Road & Brigade Road Junction, Bengaluru");
        suggestions.add("Town Hall / JC Road, Bengaluru");
        suggestions.add("Koramangala 80 Feet Road, Bengaluru");
        suggestions.add("Jayanagar 4th Block Complex, Bengaluru");
        suggestions.add("Majestic (Kempegowda Bus Station), Bengaluru");
        suggestions.add("Electronic City, Bengaluru");
        suggestions.add("Whitefield, Bengaluru");
        suggestions.add("Marathahalli, Bengaluru");

        try {
            for (String dbLoc : eventDAO.findDistinctPublicLocations()) {
                if (!suggestions.contains(dbLoc)) {
                    suggestions.add(dbLoc);
                }
            }
        } catch (Exception ignored) {
            // Keep default suggestions if DB is temporarily unavailable
        }
        return suggestions;
    }

    public RouteSearchResult searchRoute(String rawSource, String rawDestination) {
        String source = rawSource == null ? "" : rawSource.trim();
        String destination = rawDestination == null ? "" : rawDestination.trim();

        if (source.length() < 2 || destination.length() < 2) {
            return RouteSearchResult.unableToDetermine(
                    "Unable to determine the route. Please enter both a source and a destination location.");
        }
        if (source.equalsIgnoreCase(destination)) {
            return RouteSearchResult.unableToDetermine(
                    "Source and destination are identical. Please enter two different locations.");
        }

        Optional<GeocodedPoint> srcOpt = geocodeLocation(source);
        if (srcOpt.isEmpty()) {
            return RouteSearchResult.unableToDetermine(
                    "Unable to determine the route: could not locate source \"" + source
                            + "\". Try selecting a suggested location or adding the city/area name.");
        }

        Optional<GeocodedPoint> dstOpt = geocodeLocation(destination);
        if (dstOpt.isEmpty()) {
            return RouteSearchResult.unableToDetermine(
                    "Unable to determine the route: could not locate destination \"" + destination
                            + "\". Try selecting a suggested location or adding the city/area name.");
        }

        GeocodedPoint src = srcOpt.get();
        GeocodedPoint dst = dstOpt.get();

        double directKm = eventService.calculateDistanceKm(src.point().lat(), src.point().lng(),
                dst.point().lat(), dst.point().lng());
        if (directKm < 0.05) {
            return RouteSearchResult.unableToDetermine(
                    "Source and destination resolve to the same point. Please choose distinct locations.");
        }

        // Obtain real road geometry (+ OSRM alternatives) with corridor fallback if OSRM is unreachable
        List<RouteGeometryResult> candidateRoutes = fetchDrivingRoutes(src.point(), dst.point());
        RouteGeometryResult routeGeo = candidateRoutes.isEmpty()
                ? buildFallbackCorridor(src.point(), dst.point(), directKm)
                : candidateRoutes.get(0);

        // Fetch ONLY APPROVED active/upcoming disruptions from MySQL via JDBC PreparedStatement
        List<Event> approvedEvents = eventDAO.findActiveAndUpcomingApprovedEvents();
        List<MatchedDisruption> matches = findDisruptionsAlongRoute(routeGeo.points(), approvedEvents);

        if (matches.isEmpty()) {
            return new RouteSearchResult(
                    Status.NO_DISRUPTIONS_FOUND,
                    src.label(),
                    dst.label(),
                    src.point(),
                    dst.point(),
                    routeGeo.points(),
                    routeGeo.distanceKm(),
                    routeGeo.estimatedMinutes(),
                    routeGeo.approximation(),
                    "No reported disruptions found along the route between " + src.label() + " and " + dst.label() + ".",
                    List.of()
            );
        }

        RouteSearchResult result = new RouteSearchResult(
                Status.DISRUPTIONS_FOUND,
                src.label(),
                dst.label(),
                src.point(),
                dst.point(),
                routeGeo.points(),
                routeGeo.distanceKm(),
                routeGeo.estimatedMinutes(),
                routeGeo.approximation(),
                matches.size() + " reported road disruption(s) found along this route.",
                matches
        );

        if (!routeGeo.approximation()) {
            findBestAlternativeRoute(src.point(), dst.point(), candidateRoutes, matches, approvedEvents)
                    .ifPresent(alt -> result.attachAlternativeRoute(
                            alt.points(),
                            alt.distanceKm(),
                            alt.estimatedMinutes(),
                            alt.summary()
                    ));
        }

        return result;
    }

    /**
     * Evaluates every approved event's coordinates against the route polyline segments.
     * Package-private for unit testing.
     */
    List<MatchedDisruption> findDisruptionsAlongRoute(List<LatLng> routePoints, List<Event> candidates) {
        if (routePoints == null || routePoints.size() < 2 || candidates == null || candidates.isEmpty()) {
            return List.of();
        }

        List<MatchedDisruption> matched = new ArrayList<>();
        for (Event ev : candidates) {
            double minDistanceKm = minimumDistanceToPolylineKm(ev.getLatitude(), ev.getLongitude(), routePoints);
            if (minDistanceKm <= ROUTE_CORRIDOR_THRESHOLD_KM) {
                matched.add(new MatchedDisruption(ev, minDistanceKm));
            }
        }

        matched.sort(Comparator.comparingDouble(MatchedDisruption::distanceFromRouteKm));
        return matched;
    }

    double minimumDistanceToPolylineKm(double pointLat, double pointLng, List<LatLng> polyline) {
        double minKm = Double.MAX_VALUE;
        for (int i = 0; i < polyline.size() - 1; i++) {
            double d = distancePointToSegmentKm(
                    pointLat, pointLng,
                    polyline.get(i).lat(), polyline.get(i).lng(),
                    polyline.get(i + 1).lat(), polyline.get(i + 1).lng()
            );
            if (d < minKm) {
                minKm = d;
            }
        }
        return minKm;
    }

    /**
     * Computes shortest distance in km from point P to line segment AB using local equirectangular projection.
     */
    private double distancePointToSegmentKm(double pLat, double pLng,
                                            double aLat, double aLng,
                                            double bLat, double bLng) {
        double meanLatRad = Math.toRadians((aLat + bLat + pLat) / 3.0);
        double kmPerDegLat = 111.32;
        double kmPerDegLng = 111.32 * Math.cos(meanLatRad);

        double ax = aLng * kmPerDegLng;
        double ay = aLat * kmPerDegLat;
        double bx = bLng * kmPerDegLng;
        double by = bLat * kmPerDegLat;
        double px = pLng * kmPerDegLng;
        double py = pLat * kmPerDegLat;

        double dx = bx - ax;
        double dy = by - ay;
        double lenSq = dx * dx + dy * dy;

        if (lenSq < 1e-12) {
            return Math.hypot(px - ax, py - ay);
        }

        double t = ((px - ax) * dx + (py - ay) * dy) / lenSq;
        t = Math.max(0.0, Math.min(1.0, t));

        double projX = ax + t * dx;
        double projY = ay + t * dy;
        return Math.hypot(px - projX, py - projY);
    }

    private Optional<GeocodedPoint> geocodeLocation(String query) {
        // 1. Direct "lat, lng" coordinates
        Matcher coordMatcher = COORD_PATTERN.matcher(query);
        if (coordMatcher.matches()) {
            double lat = Double.parseDouble(coordMatcher.group(1));
            double lng = Double.parseDouble(coordMatcher.group(2));
            if (lat >= -90 && lat <= 90 && lng >= -180 && lng <= 180) {
                return Optional.of(new GeocodedPoint(query, new LatLng(lat, lng)));
            }
        }

        // 2. Match known local landmarks (instant response, works offline too)
        String lower = query.toLowerCase(Locale.ROOT);
        for (Map.Entry<String, LatLng> entry : KNOWN_LANDMARKS.entrySet()) {
            if (lower.contains(entry.getKey())) {
                return Optional.of(new GeocodedPoint(query, entry.getValue()));
            }
        }

        // 3. Match stored public event location or road in MySQL
        try {
            Optional<Event> dbMatch = eventDAO.findFirstMatchingPublicLocation(query);
            if (dbMatch.isPresent()) {
                Event ev = dbMatch.get();
                return Optional.of(new GeocodedPoint(ev.getLocationName(),
                        new LatLng(ev.getLatitude(), ev.getLongitude())));
            }
        } catch (Exception ex) {
            log.debug("DB location lookup skipped: {}", ex.getMessage());
        }

        // 4. OpenStreetMap Nominatim Geocoding API for arbitrary places/streets
        try {
            String encoded = URLEncoder.encode(query, StandardCharsets.UTF_8);
            URI uri = URI.create("https://nominatim.openstreetmap.org/search?format=json&limit=1&q=" + encoded);
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(5))
                    .header("User-Agent", "RouteAlert-CommunityRoadAwareness/1.0")
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 200) {
                JsonNode root = objectMapper.readTree(response.body());
                if (root.isArray() && !root.isEmpty()) {
                    JsonNode first = root.get(0);
                    double lat = first.get("lat").asDouble();
                    double lon = first.get("lon").asDouble();
                    String display = first.has("display_name") ? first.get("display_name").asText() : query;
                    String shortLabel = display.contains(",")
                            ? display.substring(0, Math.min(display.indexOf(',', display.indexOf(',') + 1) > 0
                            ? display.indexOf(',', display.indexOf(',') + 1) : display.length(), 65))
                            : display;
                    return Optional.of(new GeocodedPoint(shortLabel, new LatLng(lat, lon)));
                }
            }
        } catch (Exception ex) {
            log.warn("Nominatim geocoding failed for '{}': {}", query, ex.getMessage());
        }

        return Optional.empty();
    }

    private List<RouteGeometryResult> fetchDrivingRoutes(LatLng src, LatLng dst) {
        try {
            String url = String.format(Locale.ROOT,
                    "https://router.project-osrm.org/route/v1/driving/%.6f,%.6f;%.6f,%.6f?overview=full&geometries=geojson&alternatives=true",
                    src.lng(), src.lat(), dst.lng(), dst.lat());
            return parseOsrmRoutes(url);
        } catch (Exception ex) {
            log.warn("OSRM routing service unavailable, falling back to corridor geometry: {}", ex.getMessage());
            return List.of();
        }
    }

    private Optional<AlternativeCandidate> findBestAlternativeRoute(LatLng src,
                                                                    LatLng dst,
                                                                    List<RouteGeometryResult> osrmCandidates,
                                                                    List<MatchedDisruption> primaryMatches,
                                                                    List<Event> approvedEvents) {
        int primaryCount = primaryMatches.size();

        // 1. Check OSRM native alternative corridors first
        for (int i = 1; i < osrmCandidates.size(); i++) {
            RouteGeometryResult cand = osrmCandidates.get(i);
            List<MatchedDisruption> candMatches = findDisruptionsAlongRoute(cand.points(), approvedEvents);
            if (candMatches.isEmpty()) {
                return Optional.of(new AlternativeCandidate(
                        cand.points(), cand.distanceKm(), cand.estimatedMinutes(),
                        "Alternative driving route calculated by OSRM avoiding reported disruptions."));
            }
        }

        // 2. If primary disruption lies on the only OSRM corridor, compute perpendicular bypass waypoints via OSRM
        Event primaryDisruption = primaryMatches.get(0).event();
        double dLat = dst.lat() - src.lat();
        double dLng = dst.lng() - src.lng();
        double len = Math.hypot(dLat, dLng);
        if (len < 1e-6) {
            return Optional.empty();
        }

        // ~1.8 km perpendicular offset around the reported disruption coordinate
        double offsetDeg = 0.017;
        double perpLat = (-dLng / len) * offsetDeg;
        double perpLng = (dLat / len) * offsetDeg;

        LatLng[] bypassWaypoints = new LatLng[]{
                new LatLng(primaryDisruption.getLatitude() + perpLat, primaryDisruption.getLongitude() + perpLng),
                new LatLng(primaryDisruption.getLatitude() - perpLat, primaryDisruption.getLongitude() - perpLng)
        };

        AlternativeCandidate bestBypass = null;
        int bestMatchCount = primaryCount;

        for (LatLng wp : bypassWaypoints) {
            String url = String.format(Locale.ROOT,
                    "https://router.project-osrm.org/route/v1/driving/%.6f,%.6f;%.6f,%.6f;%.6f,%.6f?overview=full&geometries=geojson",
                    src.lng(), src.lat(), wp.lng(), wp.lat(), dst.lng(), dst.lat());
            List<RouteGeometryResult> detours = parseOsrmRoutes(url);
            if (!detours.isEmpty()) {
                RouteGeometryResult detour = detours.get(0);
                List<MatchedDisruption> detourMatches = findDisruptionsAlongRoute(detour.points(), approvedEvents);
                if (detourMatches.size() < bestMatchCount) {
                    bestMatchCount = detourMatches.size();
                    String summary = detourMatches.isEmpty()
                            ? "Detour route calculated by OSRM bypassing the reported disruption area."
                            : "Bypass route calculated by OSRM reducing route disruption overlap.";
                    bestBypass = new AlternativeCandidate(
                            detour.points(), detour.distanceKm(), detour.estimatedMinutes(), summary);
                } else if (detourMatches.isEmpty() && bestBypass != null && detour.distanceKm() < bestBypass.distanceKm()) {
                    bestBypass = new AlternativeCandidate(
                            detour.points(), detour.distanceKm(), detour.estimatedMinutes(), bestBypass.summary());
                }
            }
        }
        return Optional.ofNullable(bestBypass);
    }

    private List<RouteGeometryResult> parseOsrmRoutes(String url) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(6))
                    .header("User-Agent", "RouteAlert-CommunityRoadAwareness/1.0")
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return List.of();
            }
            JsonNode root = objectMapper.readTree(response.body());
            JsonNode routes = root.path("routes");
            if (!routes.isArray() || routes.isEmpty()) {
                return List.of();
            }
            List<RouteGeometryResult> parsed = new ArrayList<>();
            for (JsonNode route : routes) {
                double distKm = route.path("distance").asDouble(0.0) / 1000.0;
                int mins = (int) Math.max(1, Math.round(route.path("duration").asDouble(0.0) / 60.0));
                JsonNode coords = route.path("geometry").path("coordinates");
                List<LatLng> points = new ArrayList<>();
                if (coords.isArray()) {
                    for (JsonNode pair : coords) {
                        double lng = pair.get(0).asDouble();
                        double lat = pair.get(1).asDouble();
                        points.add(new LatLng(lat, lng));
                    }
                }
                if (points.size() >= 2) {
                    parsed.add(new RouteGeometryResult(points, distKm, mins, false));
                }
            }
            return parsed;
        } catch (Exception ex) {
            log.warn("OSRM request failed ({}): {}", url, ex.getMessage());
            return List.of();
        }
    }

    private RouteGeometryResult buildFallbackCorridor(LatLng src, LatLng dst, double directKm) {
        List<LatLng> points = new ArrayList<>();
        int steps = Math.max(10, (int) Math.ceil(directKm * 4));
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            points.add(new LatLng(
                    src.lat() + t * (dst.lat() - src.lat()),
                    src.lng() + t * (dst.lng() - src.lng())
            ));
        }
        int approxMinutes = (int) Math.max(2, Math.round((directKm / 28.0) * 60.0));
        return new RouteGeometryResult(points, directKm, approxMinutes, true);
    }

    private record GeocodedPoint(String label, LatLng point) {
    }

    private record RouteGeometryResult(List<LatLng> points, double distanceKm, int estimatedMinutes, boolean approximation) {
    }

    private record AlternativeCandidate(List<LatLng> points, double distanceKm, int estimatedMinutes, String summary) {
    }
}
