package com.routealert.model;

import com.routealert.enums.RewardActionType;

import java.time.LocalDateTime;

/**
 * Immutable audit record representing points credited to a contributor's balance.
 */
public class RewardTransaction {

    private Long transactionId;
    private Long userId;
    private RewardActionType actionType;
    private int pointsDelta;
    private String referenceKey;
    private String description;
    private LocalDateTime createdAt;

    public Long getTransactionId() {
        return transactionId;
    }

    public void setTransactionId(Long transactionId) {
        this.transactionId = transactionId;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public RewardActionType getActionType() {
        return actionType;
    }

    public void setActionType(RewardActionType actionType) {
        this.actionType = actionType;
    }

    public int getPointsDelta() {
        return pointsDelta;
    }

    public void setPointsDelta(int pointsDelta) {
        this.pointsDelta = pointsDelta;
    }

    public String getReferenceKey() {
        return referenceKey;
    }

    public void setReferenceKey(String referenceKey) {
        this.referenceKey = referenceKey;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
