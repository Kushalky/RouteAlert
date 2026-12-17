package com.routealert.model;

import com.routealert.enums.AchievementLevel;

/**
 * Projection representing a single row on the RouteAlert Community Leaderboard.
 */
public class LeaderboardEntry {

    private final int rank;
    private final Long userId;
    private final String fullName;
    private final int totalPoints;
    private final AchievementLevel achievementLevel;

    public LeaderboardEntry(int rank, Long userId, String fullName, int totalPoints) {
        this.rank = rank;
        this.userId = userId;
        this.fullName = fullName;
        this.totalPoints = Math.max(0, totalPoints);
        this.achievementLevel = AchievementLevel.forPoints(this.totalPoints);
    }

    public int getRank() {
        return rank;
    }

    public Long getUserId() {
        return userId;
    }

    public String getFullName() {
        return fullName;
    }

    public int getTotalPoints() {
        return totalPoints;
    }

    public AchievementLevel getAchievementLevel() {
        return achievementLevel;
    }
}
