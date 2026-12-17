package com.routealert.service;

import com.routealert.dao.RewardDAO;
import com.routealert.dao.UserDAO;
import com.routealert.enums.AchievementLevel;
import com.routealert.enums.ReportStatus;
import com.routealert.enums.RewardActionType;
import com.routealert.model.LeaderboardEntry;
import com.routealert.model.Report;
import com.routealert.model.RewardTransaction;
import com.routealert.model.User;
import com.routealert.security.SessionManager;
import org.springframework.stereotype.Service;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/**
 * Backend-enforced RouteAlert Rewards engine.
 * All point credits happen inside JDBC transactions guarded by unique reference keys.
 */
@Service
public class RewardService {

    private final RewardDAO rewardDAO;
    private final UserDAO userDAO;
    private final SessionManager sessionManager;

    public RewardService(RewardDAO rewardDAO, UserDAO userDAO, SessionManager sessionManager) {
        this.rewardDAO = rewardDAO;
        this.userDAO = userDAO;
        this.sessionManager = sessionManager;
    }

    /**
     * Awards +50 points strictly after an admin approves a report (never for PENDING or REJECTED).
     * Duplicate awards for the same report/event are prevented by unique reference keys.
     */
    public boolean awardForApprovedReportWithinTx(Connection conn, Report report) throws SQLException {
        if (report == null || report.getUserId() == null) {
            return false;
        }
        String refKey = report.getEventId() != null
                ? "APPROVED_EVENT:" + report.getEventId()
                : "APPROVED_REPORT:" + report.getReportId();
        String title = report.getEventTitle() != null ? report.getEventTitle() : ("Report #" + report.getReportId());
        return awardWithinTransaction(
                conn,
                report.getUserId(),
                RewardActionType.APPROVED_REPORT,
                refKey,
                "Approved disruption report: " + title
        );
    }

    public boolean awardForConfirmationWithinTx(Connection conn, Long userId, Long eventId, String eventTitle)
            throws SQLException {
        if (userId == null || eventId == null) {
            return false;
        }
        String refKey = "CONFIRMED_DISRUPTION:" + userId + ":" + eventId;
        String desc = "Confirmed active disruption: " + (eventTitle != null ? eventTitle : "Event #" + eventId);
        return awardWithinTransaction(conn, userId, RewardActionType.CONFIRMED_DISRUPTION, refKey, desc);
    }

    public boolean awardForRoadStatusUpdateWithinTx(Connection conn, Long userId, Long eventId, String statusChoice)
            throws SQLException {
        if (userId == null || eventId == null) {
            return false;
        }
        String refKey = "ROAD_STATUS_UPDATE:" + userId + ":" + eventId;
        String desc = "Road status update (" + statusChoice + ") for Event #" + eventId;
        return awardWithinTransaction(conn, userId, RewardActionType.ROAD_STATUS_UPDATE, refKey, desc);
    }

    public boolean awardForHelpfulFeedbackWithinTx(Connection conn, Long userId, String feedbackRefKey, String detail)
            throws SQLException {
        if (userId == null || feedbackRefKey == null || feedbackRefKey.isBlank()) {
            return false;
        }
        String refKey = "HELPFUL_FEEDBACK:" + feedbackRefKey;
        return awardWithinTransaction(conn, userId, RewardActionType.HELPFUL_FEEDBACK, refKey, detail);
    }

    public boolean awardWithinTransaction(Connection conn,
                                          Long userId,
                                          RewardActionType actionType,
                                          String referenceKey,
                                          String description) throws SQLException {
        if (userId == null || actionType == null || referenceKey == null || referenceKey.isBlank()) {
            return false;
        }
        if (rewardDAO.existsByReferenceKey(conn, referenceKey)) {
            return false;
        }

        RewardTransaction tx = new RewardTransaction();
        tx.setUserId(userId);
        tx.setActionType(actionType);
        tx.setPointsDelta(actionType.getPoints());
        tx.setReferenceKey(referenceKey);
        tx.setDescription(description != null ? description : actionType.getDisplayName());

        rewardDAO.save(conn, tx);
        userDAO.addRewardPoints(conn, userId, actionType.getPoints());
        return true;
    }

    public void syncSessionPoints(Long userId) {
        if (userId == null) {
            return;
        }
        userDAO.findById(userId).ifPresent(fresh ->
                sessionManager.updateCurrentUserPointsIfMatching(userId, fresh.getRewardPoints()));
    }

    public int getUserTotalPoints(Long userId) {
        if (userId == null) {
            return 0;
        }
        return userDAO.findById(userId).map(User::getRewardPoints).orElse(0);
    }

    public AchievementLevel getAchievementLevel(int totalPoints) {
        return AchievementLevel.forPoints(totalPoints);
    }

    public List<RewardTransaction> getTransactionHistory(Long userId) {
        if (userId == null) {
            return List.of();
        }
        return rewardDAO.findByUserId(userId);
    }

    public List<LeaderboardEntry> getLeaderboard(int limit) {
        return userDAO.findLeaderboard(Math.max(1, limit));
    }

    /**
     * Guard helper verifying that only APPROVED reports qualify for report submission rewards.
     */
    public boolean isReportRewardEligible(ReportStatus status) {
        return status == ReportStatus.APPROVED;
    }
}
