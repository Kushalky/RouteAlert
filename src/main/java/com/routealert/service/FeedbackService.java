package com.routealert.service;

import com.routealert.dao.DatabaseConnection;
import com.routealert.dao.FeedbackDAO;
import com.routealert.enums.FeedbackType;
import com.routealert.exceptions.DatabaseOperationException;
import com.routealert.exceptions.DuplicateReportException;
import com.routealert.exceptions.InvalidEventException;
import com.routealert.model.Feedback;
import com.routealert.model.User;
import com.routealert.security.SessionManager;
import org.springframework.stereotype.Service;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;

/**
 * Coordinates General, Route, Disruption, and AI Assistant feedback with
 * duplicate prevention, JDBC transactions, and backend reward points allocation.
 */
@Service
public class FeedbackService {

    public static final List<String> GENERAL_CATEGORIES = List.of(
            "Website Experience",
            "Route Search",
            "AI Assistant",
            "Disruption Information",
            "Suggestions",
            "Other"
    );

    private final DatabaseConnection db;
    private final FeedbackDAO feedbackDAO;
    private final RewardService rewardService;
    private final SessionManager sessionManager;

    public FeedbackService(DatabaseConnection db,
                           FeedbackDAO feedbackDAO,
                           RewardService rewardService,
                           SessionManager sessionManager) {
        this.db = db;
        this.feedbackDAO = feedbackDAO;
        this.rewardService = rewardService;
        this.sessionManager = sessionManager;
    }

    public SubmissionOutcome submitGeneralFeedback(User user, Integer rating, String category, String comment) {
        if (rating == null || rating < 1 || rating > 5) {
            throw new InvalidEventException("Please select an overall rating from 1 to 5 stars.");
        }
        if (category == null || category.isBlank()) {
            throw new InvalidEventException("Please select a feedback category.");
        }
        String trimmed = comment == null ? "" : comment.trim();
        if (trimmed.length() < 5) {
            throw new InvalidEventException("Please write at least 5 characters of feedback.");
        }

        String actorKey = sessionManager.getActorKey();
        String dedupKey = "GENERAL:" + actorKey + ":" + Integer.toHexString((category + "|" + trimmed.toLowerCase(Locale.ROOT)).hashCode());
        if (feedbackDAO.existsByDedupKey(dedupKey)) {
            throw new DuplicateReportException("You have already submitted this exact feedback.");
        }

        Feedback feedback = new Feedback();
        feedback.setUserId(user != null ? user.getUserId() : null);
        feedback.setVisitorToken(actorKey);
        feedback.setFeedbackType(FeedbackType.GENERAL);
        feedback.setRating(rating);
        feedback.setCategory(category.trim());
        feedback.setCommentText(trimmed);
        feedback.setDedupKey(dedupKey);

        return persistFeedbackWithOptionalReward(feedback, user, dedupKey,
                "Submitted helpful platform feedback (" + category + ")", false);
    }

    public SubmissionOutcome submitRouteFeedback(User user, String routeSummary, String choiceValue) {
        if (routeSummary == null || routeSummary.isBlank() || choiceValue == null || choiceValue.isBlank()) {
            throw new InvalidEventException("Route summary and feedback choice are required.");
        }
        String actorKey = sessionManager.getActorKey();
        String normalizedRoute = routeSummary.trim().toLowerCase(Locale.ROOT);
        String dedupKey = "ROUTE:" + actorKey + ":" + Integer.toHexString(normalizedRoute.hashCode());
        if (feedbackDAO.existsByDedupKey(dedupKey)) {
            throw new DuplicateReportException("You already rated route information for this trip.");
        }

        Feedback feedback = new Feedback();
        feedback.setUserId(user != null ? user.getUserId() : null);
        feedback.setVisitorToken(actorKey);
        feedback.setFeedbackType(FeedbackType.ROUTE);
        feedback.setChoiceValue(choiceValue.trim());
        feedback.setTargetRef(routeSummary.trim());
        feedback.setDedupKey(dedupKey);

        return persistFeedbackWithOptionalReward(feedback, user, dedupKey,
                "Route helpfulness feedback (" + choiceValue + ")", false);
    }

    public SubmissionOutcome submitDisruptionFeedback(User user, Long eventId, String choiceValue) {
        if (eventId == null || choiceValue == null || choiceValue.isBlank()) {
            throw new InvalidEventException("Event and status feedback choice are required.");
        }
        String actorKey = sessionManager.getActorKey();
        String dedupKey = "DISRUPTION:" + actorKey + ":" + eventId;
        if (feedbackDAO.existsByDedupKey(dedupKey)) {
            throw new DuplicateReportException("You have already submitted road status feedback for this disruption.");
        }

        Feedback feedback = new Feedback();
        feedback.setUserId(user != null ? user.getUserId() : null);
        feedback.setVisitorToken(actorKey);
        feedback.setFeedbackType(FeedbackType.DISRUPTION);
        feedback.setEventId(eventId);
        feedback.setChoiceValue(choiceValue.trim());
        feedback.setTargetRef("Event #" + eventId);
        feedback.setDedupKey(dedupKey);

        boolean isStatusUpdate = "Still Active".equalsIgnoreCase(choiceValue.trim())
                || "Road Reopened".equalsIgnoreCase(choiceValue.trim());

        return persistFeedbackWithOptionalReward(feedback, user, dedupKey,
                "Disruption status feedback (" + choiceValue + ") on Event #" + eventId, isStatusUpdate);
    }

    public SubmissionOutcome submitAiFeedback(User user, String responseRef, String queryText, boolean helpful) {
        if (responseRef == null || responseRef.isBlank()) {
            throw new InvalidEventException("Response reference is required.");
        }
        String actorKey = sessionManager.getActorKey();
        String dedupKey = "AI:" + actorKey + ":" + responseRef.trim();
        if (feedbackDAO.existsByDedupKey(dedupKey)) {
            throw new DuplicateReportException("You have already rated this assistant response.");
        }

        String choice = helpful ? "Helpful" : "Not Helpful";
        Feedback feedback = new Feedback();
        feedback.setUserId(user != null ? user.getUserId() : null);
        feedback.setVisitorToken(actorKey);
        feedback.setFeedbackType(FeedbackType.AI_ASSISTANT);
        feedback.setChoiceValue(choice);
        feedback.setTargetRef(queryText != null && queryText.length() > 240 ? queryText.substring(0, 240) : queryText);
        feedback.setDedupKey(dedupKey);

        return persistFeedbackWithOptionalReward(feedback, user, dedupKey,
                "AI Assistant response rating (" + choice + ")", false);
    }

    public boolean hasSubmittedDisruptionFeedback(Long eventId) {
        if (eventId == null) {
            return false;
        }
        return feedbackDAO.existsByDedupKey("DISRUPTION:" + sessionManager.getActorKey() + ":" + eventId);
    }

    public boolean hasSubmittedRouteFeedback(String routeSummary) {
        if (routeSummary == null || routeSummary.isBlank()) {
            return false;
        }
        String key = "ROUTE:" + sessionManager.getActorKey() + ":"
                + Integer.toHexString(routeSummary.trim().toLowerCase(Locale.ROOT).hashCode());
        return feedbackDAO.existsByDedupKey(key);
    }

    public List<Feedback> getAllFeedback() {
        return feedbackDAO.findAll();
    }

    private SubmissionOutcome persistFeedbackWithOptionalReward(Feedback feedback,
                                                              User user,
                                                              String dedupKey,
                                                              String rewardDescription,
                                                              boolean awardRoadStatusUpdate) {
        Connection conn = null;
        int awardedPoints = 0;
        try {
            conn = db.getConnection();
            conn.setAutoCommit(false);

            feedbackDAO.save(conn, feedback);

            if (user != null && user.getUserId() != null) {
                if (awardRoadStatusUpdate && feedback.getEventId() != null) {
                    if (rewardService.awardForRoadStatusUpdateWithinTx(
                            conn, user.getUserId(), feedback.getEventId(), feedback.getChoiceValue())) {
                        awardedPoints = 15;
                    }
                } else if (feedback.getFeedbackType() == FeedbackType.GENERAL
                        || feedback.getFeedbackType() == FeedbackType.ROUTE
                        || feedback.getFeedbackType() == FeedbackType.AI_ASSISTANT) {
                    if (rewardService.awardForHelpfulFeedbackWithinTx(
                            conn, user.getUserId(), dedupKey, rewardDescription)) {
                        awardedPoints = 5;
                    }
                }
            }

            conn.commit();
            if (user != null && awardedPoints > 0) {
                rewardService.syncSessionPoints(user.getUserId());
            }
            return new SubmissionOutcome(feedback, awardedPoints);
        } catch (SQLException ex) {
            db.rollbackQuietly(conn);
            if (ex.getErrorCode() == 1062) {
                throw new DuplicateReportException("Duplicate feedback is not allowed.");
            }
            throw new DatabaseOperationException("Failed to save feedback.", ex);
        } catch (RuntimeException ex) {
            db.rollbackQuietly(conn);
            throw ex;
        } finally {
            db.closeQuietly(conn);
        }
    }

    public record SubmissionOutcome(Feedback feedback, int pointsAwarded) {
    }
}
