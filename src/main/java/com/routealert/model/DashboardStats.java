package com.routealert.model;

/**
 * Aggregated platform metrics displayed on the Home Page and Admin Dashboard.
 */
public class DashboardStats {

    private int totalReportedEvents;
    private int activeRoadClosures;
    private int communityContributors;
    private int verifiedReports;
    private int pendingReports;
    private int flaggedEvents;

    public int getTotalReportedEvents() {
        return totalReportedEvents;
    }

    public void setTotalReportedEvents(int totalReportedEvents) {
        this.totalReportedEvents = totalReportedEvents;
    }

    public int getActiveRoadClosures() {
        return activeRoadClosures;
    }

    public void setActiveRoadClosures(int activeRoadClosures) {
        this.activeRoadClosures = activeRoadClosures;
    }

    public int getCommunityContributors() {
        return communityContributors;
    }

    public void setCommunityContributors(int communityContributors) {
        this.communityContributors = communityContributors;
    }

    public int getVerifiedReports() {
        return verifiedReports;
    }

    public void setVerifiedReports(int verifiedReports) {
        this.verifiedReports = verifiedReports;
    }

    public int getPendingReports() {
        return pendingReports;
    }

    public void setPendingReports(int pendingReports) {
        this.pendingReports = pendingReports;
    }

    public int getFlaggedEvents() {
        return flaggedEvents;
    }

    public void setFlaggedEvents(int flaggedEvents) {
        this.flaggedEvents = flaggedEvents;
    }
}
