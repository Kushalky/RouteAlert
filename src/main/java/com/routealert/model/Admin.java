package com.routealert.model;

import com.routealert.enums.UserRole;

import java.time.LocalDateTime;

/**
 * Administrator user with full moderation, verification, and user-management privileges.
 */
public class Admin extends User {

    public Admin() {
        setRole(UserRole.ADMIN);
    }

    public Admin(Long userId, String fullName, String email, String passwordHash,
                 String phone, LocalDateTime createdAt) {
        super(userId, fullName, email, passwordHash, phone, UserRole.ADMIN, createdAt);
    }

    @Override
    public String getDashboardTitle() {
        return "RouteAlert Admin Verification Center";
    }

    @Override
    public boolean canModerateReports() {
        return true;
    }
}
