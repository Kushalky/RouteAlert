package com.routealert.enums;

/**
 * Defines application user roles for authentication and role-based access control.
 */
public enum UserRole {
    CONTRIBUTOR("Community Contributor"),
    ADMIN("Platform Administrator");

    private final String displayName;

    UserRole(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
