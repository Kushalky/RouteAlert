package com.routealert.service;

import com.routealert.dao.DatabaseConnection;
import com.routealert.dao.EventDAO;
import com.routealert.dao.FeedbackDAO;
import com.routealert.dao.NotificationDAO;
import com.routealert.dao.ReportDAO;
import com.routealert.dao.RoadClosureDAO;
import com.routealert.dao.UserDAO;
import com.routealert.enums.ReportStatus;
import com.routealert.enums.UserRole;
import com.routealert.exceptions.DatabaseOperationException;
import com.routealert.exceptions.InvalidEventException;
import com.routealert.exceptions.UnauthorizedAccessException;
import com.routealert.model.Event;
import com.routealert.model.Feedback;
import com.routealert.model.Notification;
import com.routealert.model.Report;
import com.routealert.model.RoadClosure;
import com.routealert.model.User;
import org.springframework.stereotype.Service;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Provides administrative moderation workflows: approving/rejecting reports, resolving events,
 * editing event/closure details, identifying duplicate reports, and managing user roles.
 */
@Service
public class AdminService {

    private final DatabaseConnection db;
    private final ReportDAO reportDAO;
    private final EventDAO eventDAO;
    private final RoadClosureDAO roadClosureDAO;
    private final NotificationDAO notificationDAO;
    private final UserDAO userDAO;
    private final EventService eventService;
    private final RewardService rewardService;
    private final FeedbackDAO feedbackDAO;

    public AdminService(DatabaseConnection db,
                        ReportDAO reportDAO,
                        EventDAO eventDAO,
                        RoadClosureDAO roadClosureDAO,
                        NotificationDAO notificationDAO,
                        UserDAO userDAO,
                        EventService eventService,
                        RewardService rewardService,
                        FeedbackDAO feedbackDAO) {
        this.db = db;
        this.reportDAO = reportDAO;
        this.eventDAO = eventDAO;
        this.roadClosureDAO = roadClosureDAO;
        this.notificationDAO = notificationDAO;
        this.userDAO = userDAO;
        this.eventService = eventService;
        this.rewardService = rewardService;
        this.feedbackDAO = feedbackDAO;
    }

    private void requireAdmin(User actor) {
        if (actor == null || !actor.canModerateReports()) {
            throw new UnauthorizedAccessException("Administrator privileges are required for this action.");
        }
    }

    public List<Report> getAllReports(User actor) {
        requireAdmin(actor);
        List<Report> reports = reportDAO.findAll();
        annotatePotentialDuplicates(reports);
        return reports;
    }

    public List<Report> getPendingReports(User actor) {
        requireAdmin(actor);
        List<Report> pending = reportDAO.findByStatus(ReportStatus.PENDING);
        annotatePotentialDuplicates(pending);
        return pending;
    }

    public List<Report> getFlaggedReports(User actor) {
        requireAdmin(actor);
        return reportDAO.findFlaggedReports();
    }

    public List<User> getAllUsers(User actor) {
        requireAdmin(actor);
        return userDAO.findAll();
    }

    public List<Feedback> getAllFeedback(User actor) {
        requireAdmin(actor);
        return feedbackDAO.findAll();
    }

    public void approveReport(User actor, Long reportId, String adminRemarks) {
        requireAdmin(actor);
        Report report = reportDAO.findById(reportId)
                .orElseThrow(() -> new InvalidEventException("Report not found."));

        String remarks = (adminRemarks != null && !adminRemarks.isBlank())
                ? adminRemarks.trim()
                : "Verified and approved by RouteAlert admin.";

        Connection conn = null;
        try {
            conn = db.getConnection();
            conn.setAutoCommit(false);

            reportDAO.updateModerationStatus(conn, reportId, ReportStatus.APPROVED, remarks);
            if (report.getEventId() != null) {
                eventDAO.updateStatus(conn, report.getEventId(), ReportStatus.APPROVED);
            }
            boolean rewarded = rewardService.awardForApprovedReportWithinTx(conn, report);
            String rewardNote = rewarded ? " You earned +50 RouteAlert reward points!" : "";
            notificationDAO.save(conn, new Notification(
                    report.getUserId(),
                    "Your report \"" + safeTitle(report) + "\" was APPROVED and is now visible on the Live Map." + rewardNote
            ));

            conn.commit();
            if (rewarded) {
                rewardService.syncSessionPoints(report.getUserId());
            }
        } catch (SQLException ex) {
            db.rollbackQuietly(conn);
            throw new DatabaseOperationException("Failed to approve report.", ex);
        } finally {
            db.closeQuietly(conn);
        }
    }

    public void rejectReport(User actor, Long reportId, String rejectionRemarks) {
        requireAdmin(actor);
        if (rejectionRemarks == null || rejectionRemarks.trim().length() < 5) {
            throw new InvalidEventException("Please provide clear rejection remarks (at least 5 characters).");
        }
        Report report = reportDAO.findById(reportId)
                .orElseThrow(() -> new InvalidEventException("Report not found."));

        Connection conn = null;
        try {
            conn = db.getConnection();
            conn.setAutoCommit(false);

            reportDAO.updateModerationStatus(conn, reportId, ReportStatus.REJECTED, rejectionRemarks.trim());
            if (report.getEventId() != null) {
                eventDAO.updateStatus(conn, report.getEventId(), ReportStatus.REJECTED);
            }
            notificationDAO.save(conn, new Notification(
                    report.getUserId(),
                    "Your report \"" + safeTitle(report) + "\" was REJECTED. Remarks: " + rejectionRemarks.trim()
            ));

            conn.commit();
        } catch (SQLException ex) {
            db.rollbackQuietly(conn);
            throw new DatabaseOperationException("Failed to reject report.", ex);
        } finally {
            db.closeQuietly(conn);
        }
    }

    public void markEventResolved(User actor, Long eventId, String remarks) {
        requireAdmin(actor);
        Event event = eventDAO.findById(eventId)
                .orElseThrow(() -> new InvalidEventException("Event not found."));

        String resolvedNote = (remarks != null && !remarks.isBlank())
                ? remarks.trim()
                : "Disruption cleared and marked resolved by administrator.";

        Connection conn = null;
        try {
            conn = db.getConnection();
            conn.setAutoCommit(false);

            eventDAO.updateStatus(conn, eventId, ReportStatus.RESOLVED);
            reportDAO.updateStatusByEventId(conn, eventId, ReportStatus.RESOLVED, resolvedNote);

            conn.commit();
        } catch (SQLException ex) {
            db.rollbackQuietly(conn);
            throw new DatabaseOperationException("Failed to mark event as resolved.", ex);
        } finally {
            db.closeQuietly(conn);
        }
    }

    public void updateEventDetails(User actor, Event updatedEvent, RoadClosure updatedClosure) {
        requireAdmin(actor);
        if (updatedEvent == null || updatedEvent.getEventId() == null) {
            throw new InvalidEventException("Valid event ID is required.");
        }
        eventService.validateCoordinates(updatedEvent.getLatitude(), updatedEvent.getLongitude());
        eventService.validateEventWindow(updatedEvent.getStartTime(), updatedEvent.getEndTime());

        Connection conn = null;
        try {
            conn = db.getConnection();
            conn.setAutoCommit(false);

            eventDAO.update(conn, updatedEvent);
            if (updatedClosure != null) {
                updatedClosure.setEventId(updatedEvent.getEventId());
                if (roadClosureDAO.findByEventId(updatedEvent.getEventId()).isPresent()) {
                    roadClosureDAO.update(conn, updatedClosure);
                } else {
                    roadClosureDAO.save(conn, updatedClosure);
                }
            }

            conn.commit();
        } catch (SQLException ex) {
            db.rollbackQuietly(conn);
            throw new DatabaseOperationException("Failed to update event details.", ex);
        } finally {
            db.closeQuietly(conn);
        }
    }

    public void updateUserRole(User actor, Long targetUserId, UserRole newRole) {
        requireAdmin(actor);
        if (actor.getUserId().equals(targetUserId) && newRole != UserRole.ADMIN) {
            throw new InvalidEventException("You cannot demote your own active administrator account.");
        }
        userDAO.updateRole(targetUserId, newRole);
    }

    /**
     * Identifies potentially duplicate reports based on matching category and road/location similarity.
     */
    private void annotatePotentialDuplicates(List<Report> reports) {
        Map<String, List<Report>> grouped = new HashMap<>();
        for (Report r : reports) {
            if (r.getReportStatus() == ReportStatus.REJECTED || r.getReportStatus() == ReportStatus.EXPIRED) {
                continue;
            }
            String key = (r.getEventCategory() != null ? r.getEventCategory().name() : "NONE")
                    + "::"
                    + (r.getRoadName() != null ? r.getRoadName().trim().toLowerCase() : "");
            grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(r);
        }
        for (List<Report> bucket : grouped.values()) {
            if (bucket.size() > 1) {
                for (Report r : bucket) {
                    r.setPotentialDuplicate(true);
                }
            }
        }
    }

    private String safeTitle(Report report) {
        return report.getEventTitle() != null ? report.getEventTitle() : ("Report #" + report.getReportId());
    }
}
