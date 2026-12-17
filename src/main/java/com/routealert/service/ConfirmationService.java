package com.routealert.service;

import com.routealert.dao.ConfirmationDAO;
import com.routealert.dao.DatabaseConnection;
import com.routealert.dao.EventDAO;
import com.routealert.enums.ConfirmationStatus;
import com.routealert.enums.ReportStatus;
import com.routealert.exceptions.DatabaseOperationException;
import com.routealert.exceptions.DuplicateReportException;
import com.routealert.exceptions.InvalidEventException;
import com.routealert.exceptions.UnauthorizedAccessException;
import com.routealert.model.Confirmation;
import com.routealert.model.Event;
import com.routealert.model.User;
import org.springframework.stereotype.Service;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;

/**
 * Handles community confirmations and inaccuracy flags while preventing duplicate votes per user
 * and awarding +10 reward points inside the confirmation JDBC transaction.
 */
@Service
public class ConfirmationService {

    private final DatabaseConnection db;
    private final ConfirmationDAO confirmationDAO;
    private final EventDAO eventDAO;
    private final RewardService rewardService;

    public ConfirmationService(DatabaseConnection db,
                               ConfirmationDAO confirmationDAO,
                               EventDAO eventDAO,
                               RewardService rewardService) {
        this.db = db;
        this.confirmationDAO = confirmationDAO;
        this.eventDAO = eventDAO;
        this.rewardService = rewardService;
    }

    public Confirmation submitFeedback(User user, Long eventId, ConfirmationStatus status) {
        if (user == null || user.getUserId() == null) {
            throw new UnauthorizedAccessException("Please log in to confirm or flag a disruption report.");
        }
        Event event = eventDAO.findById(eventId)
                .orElseThrow(() -> new InvalidEventException("Event could not be found."));

        if (event.getStatus() != ReportStatus.APPROVED) {
            throw new InvalidEventException("Community feedback can only be submitted for approved events.");
        }

        Optional<Confirmation> existing = confirmationDAO.findByUserAndEvent(user.getUserId(), eventId);
        if (existing.isPresent()) {
            Confirmation current = existing.get();
            if (current.getConfirmationStatus() == status) {
                throw new DuplicateReportException("You have already marked this report as " + status.getDisplayName() + ".");
            }
            throw new DuplicateReportException(
                    "You have already submitted feedback (" + current.getConfirmationStatus().getDisplayName() + ") for this event.");
        }

        Confirmation confirmation = new Confirmation(user.getUserId(), eventId, status);
        Connection conn = null;
        try {
            conn = db.getConnection();
            conn.setAutoCommit(false);

            confirmationDAO.save(conn, confirmation);
            if (status == ConfirmationStatus.CONFIRMED) {
                rewardService.awardForConfirmationWithinTx(conn, user.getUserId(), eventId, event.getTitle());
            }

            conn.commit();
            rewardService.syncSessionPoints(user.getUserId());
            return confirmation;
        } catch (SQLException ex) {
            db.rollbackQuietly(conn);
            throw new DatabaseOperationException("Failed to record community feedback.", ex);
        } catch (RuntimeException ex) {
            db.rollbackQuietly(conn);
            throw ex;
        } finally {
            db.closeQuietly(conn);
        }
    }

    public Optional<ConfirmationStatus> getUserFeedbackStatus(Long userId, Long eventId) {
        if (userId == null || eventId == null) {
            return Optional.empty();
        }
        return confirmationDAO.findByUserAndEvent(userId, eventId)
                .map(Confirmation::getConfirmationStatus);
    }

    public int getConfirmationCount(Long eventId) {
        return confirmationDAO.countByEventAndStatus(eventId, ConfirmationStatus.CONFIRMED);
    }

    public int getFlagCount(Long eventId) {
        return confirmationDAO.countByEventAndStatus(eventId, ConfirmationStatus.FLAGGED);
    }
}
