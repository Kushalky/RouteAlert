package com.routealert.service;

import com.routealert.dao.ConfirmationDAO;
import com.routealert.dao.EventDAO;
import com.routealert.dao.EventImageDAO;
import com.routealert.dao.ReportDAO;
import com.routealert.dao.UserDAO;
import com.routealert.enums.EventType;
import com.routealert.enums.ReportStatus;
import com.routealert.exceptions.InvalidEventException;
import com.routealert.exceptions.InvalidLocationException;
import com.routealert.model.AlternativeRouteSuggestion;
import com.routealert.model.DashboardStats;
import com.routealert.model.Event;
import com.routealert.model.EventImage;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Business logic for querying public events, validating coordinates/timings, and computing stats.
 * Demonstrates method overloading via overloaded {@code searchPublicEvents} variants.
 */
@Service
public class EventService {

    private final EventDAO eventDAO;
    private final EventImageDAO eventImageDAO;
    private final UserDAO userDAO;
    private final ReportDAO reportDAO;
    private final ConfirmationDAO confirmationDAO;
    private final ManualRouteSuggestionService routeSuggestionService;

    public EventService(EventDAO eventDAO,
                        EventImageDAO eventImageDAO,
                        UserDAO userDAO,
                        ReportDAO reportDAO,
                        ConfirmationDAO confirmationDAO,
                        ManualRouteSuggestionService routeSuggestionService) {
        this.eventDAO = eventDAO;
        this.eventImageDAO = eventImageDAO;
        this.userDAO = userDAO;
        this.reportDAO = reportDAO;
        this.confirmationDAO = confirmationDAO;
        this.routeSuggestionService = routeSuggestionService;
    }

    /**
     * Overloaded search method for quick keyword lookup on the home page.
     */
    public List<Event> searchPublicEvents(String searchQuery) {
        return eventDAO.findPublicEvents(searchQuery, null, "ALL", null, false);
    }

    /**
     * Overloaded search method supporting category, lifecycle status, date, and sort order filters.
     */
    public List<Event> searchPublicEvents(String searchQuery,
                                          EventType category,
                                          String lifecycleFilter,
                                          LocalDate dateFilter,
                                          boolean sortUpcomingFirst) {
        return eventDAO.findPublicEvents(searchQuery, category, null, lifecycleFilter, dateFilter, sortUpcomingFirst);
    }

    /**
     * Overloaded search method supporting category, location filter, lifecycle status, date, and sort order.
     */
    public List<Event> searchPublicEvents(String searchQuery,
                                          EventType category,
                                          String locationFilter,
                                          String lifecycleFilter,
                                          LocalDate dateFilter,
                                          boolean sortUpcomingFirst) {
        return eventDAO.findPublicEvents(searchQuery, category, locationFilter, lifecycleFilter, dateFilter, sortUpcomingFirst);
    }

    public List<String> getDistinctPublicLocations() {
        return eventDAO.findDistinctPublicLocations();
    }

    public List<Event> getRecentVerifiedEvents(int limit) {
        return eventDAO.findRecentApprovedEvents(limit);
    }

    public Optional<Event> getEventDetails(Long eventId) {
        if (eventId == null || eventId <= 0) {
            return Optional.empty();
        }
        return eventDAO.findById(eventId);
    }

    public List<EventImage> getEventImages(Long eventId) {
        return eventImageDAO.findByEventId(eventId);
    }

    public Optional<AlternativeRouteSuggestion> getAlternativeRoute(Event event) {
        if (event == null) {
            return Optional.empty();
        }
        return routeSuggestionService.suggestRoute(event, event.getRoadClosure());
    }

    public DashboardStats getPlatformStats() {
        DashboardStats stats = new DashboardStats();
        stats.setTotalReportedEvents(eventDAO.countTotalEvents());
        stats.setActiveRoadClosures(eventDAO.countActiveApprovedClosures());
        stats.setCommunityContributors(userDAO.countAllContributors());
        stats.setVerifiedReports(
                reportDAO.countByStatus(ReportStatus.APPROVED) + reportDAO.countByStatus(ReportStatus.RESOLVED)
        );
        stats.setPendingReports(reportDAO.countByStatus(ReportStatus.PENDING));
        stats.setFlaggedEvents(confirmationDAO.countDistinctFlaggedEvents());
        return stats;
    }

    public void validateCoordinates(Double latitude, Double longitude) {
        if (latitude == null || longitude == null) {
            throw new InvalidLocationException("Both latitude and longitude are required.");
        }
        if (Double.isNaN(latitude) || latitude < Event.MIN_LATITUDE || latitude > Event.MAX_LATITUDE) {
            throw new InvalidLocationException("Latitude must be between -90.0 and +90.0.");
        }
        if (Double.isNaN(longitude) || longitude < Event.MIN_LONGITUDE || longitude > Event.MAX_LONGITUDE) {
            throw new InvalidLocationException("Longitude must be between -180.0 and +180.0.");
        }
    }

    public void validateEventWindow(LocalDateTime startTime, LocalDateTime endTime) {
        if (startTime == null || endTime == null) {
            throw new InvalidEventException("Both start date/time and end date/time are required.");
        }
        if (!endTime.isAfter(startTime)) {
            throw new InvalidEventException("Event end date/time must be strictly after the start date/time.");
        }
    }

    /**
     * Computes great-circle distance in kilometers between two coordinates using the Haversine formula.
     */
    public double calculateDistanceKm(double lat1, double lon1, double lat2, double lon2) {
        final double earthRadiusKm = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return earthRadiusKm * c;
    }
}
