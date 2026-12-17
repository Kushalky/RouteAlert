package com.routealert.model;

import com.routealert.enums.ConfirmationStatus;

import java.time.LocalDateTime;

/**
 * Tracks a community member's verification (confirmation or flag) on an approved event.
 */
public class Confirmation {

    private Long confirmationId;
    private Long userId;
    private Long eventId;
    private ConfirmationStatus confirmationStatus;
    private LocalDateTime createdAt;

    public Confirmation() {
    }

    public Confirmation(Long userId, Long eventId, ConfirmationStatus confirmationStatus) {
        this.userId = userId;
        this.eventId = eventId;
        this.confirmationStatus = confirmationStatus;
    }

    public Long getConfirmationId() {
        return confirmationId;
    }

    public void setConfirmationId(Long confirmationId) {
        this.confirmationId = confirmationId;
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

    public ConfirmationStatus getConfirmationStatus() {
        return confirmationStatus;
    }

    public void setConfirmationStatus(ConfirmationStatus confirmationStatus) {
        this.confirmationStatus = confirmationStatus;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
