package com.routealert.model;

import java.time.LocalDateTime;

/**
 * Stores metadata for an uploaded image attached to an event report.
 */
public class EventImage {

    private Long imageId;
    private Long eventId;
    private String imagePath;
    private LocalDateTime uploadedAt;

    public EventImage() {
    }

    public EventImage(Long eventId, String imagePath) {
        this.eventId = eventId;
        this.imagePath = imagePath;
    }

    public Long getImageId() {
        return imageId;
    }

    public void setImageId(Long imageId) {
        this.imageId = imageId;
    }

    public Long getEventId() {
        return eventId;
    }

    public void setEventId(Long eventId) {
        this.eventId = eventId;
    }

    public String getImagePath() {
        return imagePath;
    }

    public void setImagePath(String imagePath) {
        this.imagePath = imagePath;
    }

    public LocalDateTime getUploadedAt() {
        return uploadedAt;
    }

    public void setUploadedAt(LocalDateTime uploadedAt) {
        this.uploadedAt = uploadedAt;
    }
}
