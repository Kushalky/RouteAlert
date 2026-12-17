package com.routealert.enums;

/**
 * Achievement tiers earned through accumulated RouteAlert reward points.
 */
public enum AchievementLevel {
    BRONZE("Bronze Contributor", 0, 199, "level-moderate"),
    SILVER("Silver Contributor", 200, 499, "status-expired"),
    GOLD("Gold Contributor", 500, 999, "status-pending"),
    CHAMPION("Community Champion", 1000, Integer.MAX_VALUE, "status-approved");

    private final String displayName;
    private final int minPoints;
    private final int maxPoints;
    private final String badgeCssClass;

    AchievementLevel(String displayName, int minPoints, int maxPoints, String badgeCssClass) {
        this.displayName = displayName;
        this.minPoints = minPoints;
        this.maxPoints = maxPoints;
        this.badgeCssClass = badgeCssClass;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getMinPoints() {
        return minPoints;
    }

    public int getMaxPoints() {
        return maxPoints;
    }

    public String getBadgeCssClass() {
        return badgeCssClass;
    }

    public static AchievementLevel forPoints(int points) {
        int safe = Math.max(0, points);
        if (safe >= CHAMPION.minPoints) {
            return CHAMPION;
        }
        if (safe >= GOLD.minPoints) {
            return GOLD;
        }
        if (safe >= SILVER.minPoints) {
            return SILVER;
        }
        return BRONZE;
    }

    public AchievementLevel nextLevel() {
        return switch (this) {
            case BRONZE -> SILVER;
            case SILVER -> GOLD;
            case GOLD -> CHAMPION;
            case CHAMPION -> null;
        };
    }
}
