package com.routealert.service;

import com.routealert.config.AppConfig;
import com.routealert.dao.DatabaseConnection;
import com.routealert.dao.EventDAO;
import com.routealert.dao.EventImageDAO;
import com.routealert.dao.ReportDAO;
import com.routealert.dao.RoadClosureDAO;
import com.routealert.enums.DisruptionLevel;
import com.routealert.enums.EventType;
import com.routealert.enums.ReportStatus;
import com.routealert.exceptions.DatabaseOperationException;
import com.routealert.exceptions.DuplicateReportException;
import com.routealert.exceptions.InvalidEventException;
import com.routealert.model.Event;
import com.routealert.model.EventImage;
import com.routealert.model.Report;
import com.routealert.model.RoadClosure;
import com.routealert.model.User;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Coordinates validated, duplicate-checked, transactional submission of road disruption reports.
 */
@Service
public class ReportService {

    private final DatabaseConnection db;
    private final EventDAO eventDAO;
    private final RoadClosureDAO roadClosureDAO;
    private final ReportDAO reportDAO;
    private final EventImageDAO eventImageDAO;
    private final EventService eventService;
    private final FileStorageService fileStorageService;
    private final AppConfig appConfig;

    public ReportService(DatabaseConnection db,
                         EventDAO eventDAO,
                         RoadClosureDAO roadClosureDAO,
                         ReportDAO reportDAO,
                         EventImageDAO eventImageDAO,
                         EventService eventService,
                         FileStorageService fileStorageService,
                         AppConfig appConfig) {
        this.db = db;
        this.eventDAO = eventDAO;
        this.roadClosureDAO = roadClosureDAO;
        this.reportDAO = reportDAO;
        this.eventImageDAO = eventImageDAO;
        this.eventService = eventService;
        this.fileStorageService = fileStorageService;
        this.appConfig = appConfig;
    }

    public Report submitReport(User submitter,
                               String title,
                               EventType category,
                               String description,
                               String locationName,
                               String roadName,
                               Double latitude,
                               Double longitude,
                               LocalDateTime startTime,
                               LocalDateTime endTime,
                               DisruptionLevel disruptionLevel,
                               String alternativeRoute,
                               String routeDescription,
                               String imageFileName,
                               byte[] imageBytes) {
        if (submitter == null || submitter.getUserId() == null) {
            throw new InvalidEventException("You must be signed in to submit a disruption report.");
        }
        if (title == null || title.trim().length() < 5) {
            throw new InvalidEventException("Event title must be at least 5 characters.");
        }
        if (category == null) {
            throw new InvalidEventException("Please select an event category.");
        }
        if (description == null || description.trim().length() < 15) {
            throw new InvalidEventException("Description must be at least 15 characters to help commuters.");
        }
        if (locationName == null || locationName.trim().length() < 3) {
            throw new InvalidEventException("Location name is required.");
        }
        if (roadName == null || roadName.trim().length() < 3) {
            throw new InvalidEventException("Affected road name is required.");
        }
        if (disruptionLevel == null) {
            throw new InvalidEventException("Please select an expected disruption level.");
        }

        eventService.validateCoordinates(latitude, longitude);
        eventService.validateEventWindow(startTime, endTime);
        checkForDuplicateReport(category, roadName.trim(), latitude, longitude, startTime, endTime);

        String storedImagePath = null;
        if (imageBytes != null && imageBytes.length > 0 && imageFileName != null && !imageFileName.isBlank()) {
            try (InputStream is = new ByteArrayInputStream(imageBytes)) {
                storedImagePath = fileStorageService.storeEventImage(imageFileName, is, imageBytes.length);
            } catch (InvalidEventException ex) {
                throw ex;
            } catch (Exception ex) {
                throw new InvalidEventException("Could not process the uploaded image.", ex);
            }
        }

        Event event = new Event();
        event.setTitle(title.trim());
        event.setCategory(category);
        event.setDescription(description.trim());
        event.setLocationName(locationName.trim());
        event.setLatitude(latitude);
        event.setLongitude(longitude);
        event.setStartTime(startTime);
        event.setEndTime(endTime);
        event.setStatus(ReportStatus.PENDING);

        RoadClosure closure = new RoadClosure();
        closure.setRoadName(roadName.trim());
        closure.setDisruptionLevel(disruptionLevel);
        closure.setAlternativeRoute(alternativeRoute != null && !alternativeRoute.isBlank() ? alternativeRoute.trim() : null);
        closure.setRouteDescription(routeDescription != null && !routeDescription.isBlank() ? routeDescription.trim() : null);

        Report report = new Report();
        report.setUserId(submitter.getUserId());
        report.setReportDescription(description.trim());
        report.setReportStatus(ReportStatus.PENDING);

        Connection conn = null;
        try {
            conn = db.getConnection();
            conn.setAutoCommit(false);

            eventDAO.save(conn, event);
            closure.setEventId(event.getEventId());
            roadClosureDAO.save(conn, closure);

            report.setEventId(event.getEventId());
            reportDAO.save(conn, report);

            if (storedImagePath != null) {
                eventImageDAO.save(conn, new EventImage(event.getEventId(), storedImagePath));
            }

            conn.commit();
            return report;
        } catch (SQLException ex) {
            db.rollbackQuietly(conn);
            fileStorageService.deleteQuietly(storedImagePath);
            throw new DatabaseOperationException("Could not save your disruption report. Changes were rolled back.", ex);
        } catch (RuntimeException ex) {
            db.rollbackQuietly(conn);
            fileStorageService.deleteQuietly(storedImagePath);
            throw ex;
        } finally {
            db.closeQuietly(conn);
        }
    }

    private void checkForDuplicateReport(EventType category,
                                         String roadName,
                                         double latitude,
                                         double longitude,
                                         LocalDateTime startTime,
                                         LocalDateTime endTime) {
        LocalDateTime windowStart = startTime.minusHours(appConfig.getDuplicateWindowHours());
        LocalDateTime windowEnd = endTime.plusHours(appConfig.getDuplicateWindowHours());
        List<Event> candidates = eventDAO.findCandidateDuplicates(category, windowStart, windowEnd);

        for (Event existing : candidates) {
            double distKm = eventService.calculateDistanceKm(
                    latitude, longitude, existing.getLatitude(), existing.getLongitude());
            boolean sameRoad = existing.getRoadClosure() != null
                    && existing.getRoadClosure().getRoadName() != null
                    && existing.getRoadClosure().getRoadName().equalsIgnoreCase(roadName);

            if (distKm <= appConfig.getDuplicateRadiusKm() || sameRoad) {
                throw new DuplicateReportException(String.format(
                        "A similar %s report (\"%s\") is already active or pending review near %s.",
                        category.getShortLabel(), existing.getTitle(), existing.getLocationName()));
            }
        }
    }

    public List<Report> getReportsForUser(Long userId) {
        return reportDAO.findByUserId(userId);
    }

    public Map<ReportStatus, Integer> getUserReportSummaryCounts(Long userId) {
        return reportDAO.getStatusCountsForUser(userId);
    }

    /**
     * Generates a CSV export of a contributor's reports for download via File/Stream I/O.
     */
    public byte[] exportUserReportsCsv(Long userId) {
        List<Report> reports = getReportsForUser(userId);
        StringBuilder sb = new StringBuilder();
        sb.append("Report ID,Event Title,Category,Location,Affected Road,Status,Submitted At,Admin Remarks\n");
        for (Report r : reports) {
            sb.append(r.getReportId()).append(',')
              .append(csvEscape(r.getEventTitle())).append(',')
              .append(csvEscape(r.getEventCategory() != null ? r.getEventCategory().getDisplayName() : "")).append(',')
              .append(csvEscape(r.getLocationName())).append(',')
              .append(csvEscape(r.getRoadName())).append(',')
              .append(r.getReportStatus().name()).append(',')
              .append(r.getSubmittedAt() != null ? r.getSubmittedAt().toString() : "").append(',')
              .append(csvEscape(r.getAdminRemarks()))
              .append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private String csvEscape(String val) {
        if (val == null) return "\"\"";
        return "\"" + val.replace("\"", "\"\"") + "\"";
    }
}
