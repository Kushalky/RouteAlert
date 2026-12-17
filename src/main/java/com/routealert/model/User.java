package com.routealert.model;

import com.routealert.enums.UserRole;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Abstract base user model demonstrating encapsulation, inheritance, and polymorphism.
 * Specialized roles ({@link Contributor}, {@link Admin}) extend this class.
 */
public abstract class User {

    private Long userId;
    private String fullName;
    private String email;
    private String passwordHash;
    private String phone;
    private UserRole role;
    private int rewardPoints;
    private LocalDateTime createdAt;

    protected User() {
    }

    protected User(Long userId, String fullName, String email, String passwordHash,
                   String phone, UserRole role, LocalDateTime createdAt) {
        this.userId = userId;
        this.fullName = fullName;
        this.email = email;
        this.passwordHash = passwordHash;
        this.phone = phone;
        this.role = role;
        this.createdAt = createdAt;
    }

    /**
     * Role-specific dashboard heading demonstrated via runtime polymorphism.
     */
    public abstract String getDashboardTitle();

    /**
     * Determines whether this user subtype has moderation privileges.
     */
    public abstract boolean canModerateReports();

    /**
     * Polymorphic factory method creating the appropriate concrete User subclass by role.
     */
    public static User ofRole(UserRole role) {
        if (role == UserRole.ADMIN) {
            return new Admin();
        }
        return new Contributor();
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public UserRole getRole() {
        return role;
    }

    public void setRole(UserRole role) {
        this.role = role;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public int getRewardPoints() {
        return rewardPoints;
    }

    public void setRewardPoints(int rewardPoints) {
        this.rewardPoints = Math.max(0, rewardPoints);
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof User user)) return false;
        return Objects.equals(userId, user.userId) && Objects.equals(email, user.email);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, email);
    }
}
