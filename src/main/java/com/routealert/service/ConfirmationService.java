package com.routealert.service;

import com.routealert.dao.ConfirmationDAO;
import com.routealert.dao.EventDAO;
import com.routealert.enums.ConfirmationStatus;
import com.routealert.enums.ReportStatus;
import com.routealert.exceptions.DuplicateReportException;
import com.routealert.exceptions.InvalidEventException;
import com.routealert.exceptions.UnauthorizedAccessException;
import com.routealert.model.Confirmation;
import com.routealert.model.Event;
import com.routealert.model.User;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Handles community confirmations and inaccuracy flags while preventing duplicate votes per user.
 */
@Service
public class ConfirmationService {

    private final ConfirmationDAO confirmationDAO;
    private final EventDAO eventDAO;

    public ConfirmationService(ConfirmationDAO confirmationDAO, EventDAO eventDAO) {
        this.confirmationDAO = confirmationDAO;
        this.eventDAO = eventDAO;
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

        return confirmationDAO.save(new Confirmation(user.getUserId(), eventId, status));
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
