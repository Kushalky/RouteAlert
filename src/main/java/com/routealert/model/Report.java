package com.routealert.model;

import com.routealert.enums.EventType;
import com.routealert.enums.ReportStatus;
import com.routealert.interfaces.Verifiable;

import java.time.LocalDateTime;

/**
 * Represents a user-submitted disruption report linked to a user and an event record.
 */
public class Report implements Verifiable {

    private Long reportId;
    private Long userId;
    private Long eventId;
    private String reportDescription;
    private ReportStatus reportStatus;
    private String adminRemarks;
    private LocalDateTime submittedAt;
    private LocalDateTime reviewedAt;

    // Joined display metadata
    private String reporterName;
    private String reporterEmail;
    private String eventTitle;
    private EventType eventCategory;
    private String locationName;
    private String roadName;
    private int confirmationCount;
    private int flagCount;
    private boolean potentialDuplicate;

    public Report() {
        this.reportStatus = ReportStatus.PENDING;
    }

    @Override
    public ReportStatus getVerificationStatus() {
        return reportStatus;
    }

    @Override
    public boolean isVerified() {
        return reportStatus == ReportStatus.APPROVED || reportStatus == ReportStatus.RESOLVED;
    }

    @Override
    public void verify(String remarks) {
        this.reportStatus = ReportStatus.APPROVED;
        this.adminRemarks = remarks;
        this.reviewedAt = LocalDateTime.now();
    }

    @Override
    public void reject(String remarks) {
        this.reportStatus = ReportStatus.REJECTED;
        this.adminRemarks = remarks;
        this.reviewedAt = LocalDateTime.now();
    }

    public Long getReportId() {
        return reportId;
    }

    public void setReportId(Long reportId) {
        this.reportId = reportId;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Long getEventId() {
        return eventId;
    }

    public void setEventId(Long eventId) {
        this.eventId = eventId;
    }

    public String getReportDescription() {
        return reportDescription;
    }

    public void setReportDescription(String reportDescription) {
        this.reportDescription = reportDescription;
    }

    public ReportStatus getReportStatus() {
        return reportStatus;
    }

    public void setReportStatus(ReportStatus reportStatus) {
        this.reportStatus = reportStatus;
    }

    public String getAdminRemarks() {
        return adminRemarks;
    }

    public void setAdminRemarks(String adminRemarks) {
        this.adminRemarks = adminRemarks;
    }

    public LocalDateTime getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(LocalDateTime submittedAt) {
        this.submittedAt = submittedAt;
    }

    public LocalDateTime getReviewedAt() {
        return reviewedAt;
    }

    public void setReviewedAt(LocalDateTime reviewedAt) {
        this.reviewedAt = reviewedAt;
    }

    public String getReporterName() {
        return reporterName;
    }

    public void setReporterName(String reporterName) {
        this.reporterName = reporterName;
    }

    public String getReporterEmail() {
        return reporterEmail;
    }

    public void setReporterEmail(String reporterEmail) {
        this.reporterEmail = reporterEmail;
    }

    public String getEventTitle() {
        return eventTitle;
    }

    public void setEventTitle(String eventTitle) {
        this.eventTitle = eventTitle;
    }

    public EventType getEventCategory() {
        return eventCategory;
    }

    public void setEventCategory(EventType eventCategory) {
        this.eventCategory = eventCategory;
    }

    public String getLocationName() {
        return locationName;
    }

    public void setLocationName(String locationName) {
        this.locationName = locationName;
    }

    public String getRoadName() {
        return roadName;
    }

    public void setRoadName(String roadName) {
        this.roadName = roadName;
    }

    public int getConfirmationCount() {
        return confirmationCount;
    }

    public void setConfirmationCount(int confirmationCount) {
        this.confirmationCount = confirmationCount;
    }

    public int getFlagCount() {
        return flagCount;
    }

    public void setFlagCount(int flagCount) {
        this.flagCount = flagCount;
    }

    public boolean isPotentialDuplicate() {
        return potentialDuplicate;
    }

    public void setPotentialDuplicate(boolean potentialDuplicate) {
        this.potentialDuplicate = potentialDuplicate;
    }
}
