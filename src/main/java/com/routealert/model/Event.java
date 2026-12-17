package com.routealert.model;

import com.routealert.enums.EventType;
import com.routealert.enums.ReportStatus;
import com.routealert.interfaces.Reportable;
import com.routealert.interfaces.Verifiable;

import java.time.LocalDateTime;

/**
 * Represents a public event or road disruption tracked on RouteAlert.
 * Implements {@link Reportable} and {@link Verifiable} domain contracts.
 */
public class Event implements Reportable, Verifiable {

    public static final double MIN_LATITUDE = -90.0;
    public static final double MAX_LATITUDE = 90.0;
    public static final double MIN_LONGITUDE = -180.0;
    public static final double MAX_LONGITUDE = 180.0;

    private Long eventId;
    private String title;
    private EventType category;
    private String description;
    private String locationName;
    private double latitude;
    private double longitude;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private ReportStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // Joined / aggregated metadata for clean UI rendering
    private RoadClosure roadClosure;
    private String reportedByName;
    private int confirmationCount;
    private int flagCount;
    private String primaryImagePath;

    public Event() {
        this.status = ReportStatus.PENDING;
    }

    @Override
    public String getReportSummary() {
        String road = roadClosure != null ? roadClosure.getRoadName() : "Unspecified road";
        return String.format("%s (%s) on %s at %s",
                title,
                category != null ? category.getShortLabel() : "Disruption",
                road,
                locationName);
    }

    @Override
    public String getAffectedLocation() {
        if (roadClosure != null && roadClosure.getRoadName() != null) {
            return roadClosure.getRoadName() + " — " + locationName;
        }
        return locationName;
    }

    @Override
    public boolean isActiveAt(LocalDateTime moment) {
        if (status != ReportStatus.APPROVED || startTime == null || endTime == null || moment == null) {
            return false;
        }
        return !moment.isBefore(startTime) && !moment.isAfter(endTime);
    }

    public boolean isUpcomingAt(LocalDateTime moment) {
        return status == ReportStatus.APPROVED && startTime != null && moment != null && startTime.isAfter(moment);
    }

    public String getLifecycleLabel() {
        LocalDateTime now = LocalDateTime.now();
        if (status == ReportStatus.RESOLVED) {
            return "Resolved";
        }
        if (status == ReportStatus.EXPIRED) {
            return "Expired";
        }
        if (status == ReportStatus.PENDING) {
            return "Pending Review";
        }
        if (status == ReportStatus.REJECTED) {
            return "Rejected";
        }
        if (isUpcomingAt(now)) {
            return "Upcoming";
        }
        return "Active Now";
    }

    @Override
    public ReportStatus getVerificationStatus() {
        return status;
    }

    @Override
    public boolean isVerified() {
        return status == ReportStatus.APPROVED || status == ReportStatus.RESOLVED;
    }

    @Override
    public void verify(String remarks) {
        this.status = ReportStatus.APPROVED;
        this.updatedAt = LocalDateTime.now();
    }

    @Override
    public void reject(String remarks) {
        this.status = ReportStatus.REJECTED;
        this.updatedAt = LocalDateTime.now();
    }

    public Long getEventId() {
        return eventId;
    }

    public void setEventId(Long eventId) {
        this.eventId = eventId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public EventType getCategory() {
        return category;
    }

    public void setCategory(EventType category) {
        this.category = category;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getLocationName() {
        return locationName;
    }

    public void setLocationName(String locationName) {
        this.locationName = locationName;
    }

    public double getLatitude() {
        return latitude;
    }

    public void setLatitude(double latitude) {
        this.latitude = latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public void setLongitude(double longitude) {
        this.longitude = longitude;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalDateTime startTime) {
        this.startTime = startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public void setEndTime(LocalDateTime endTime) {
        this.endTime = endTime;
    }

    public ReportStatus getStatus() {
        return status;
    }

    public void setStatus(ReportStatus status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public RoadClosure getRoadClosure() {
        return roadClosure;
    }

    public void setRoadClosure(RoadClosure roadClosure) {
        this.roadClosure = roadClosure;
    }

    public String getReportedByName() {
        return reportedByName;
    }

    public void setReportedByName(String reportedByName) {
        this.reportedByName = reportedByName;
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

    public String getPrimaryImagePath() {
        return primaryImagePath;
    }

    public void setPrimaryImagePath(String primaryImagePath) {
        this.primaryImagePath = primaryImagePath;
    }
}
