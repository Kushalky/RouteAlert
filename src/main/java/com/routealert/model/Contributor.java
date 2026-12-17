package com.routealert.model;

import com.routealert.enums.UserRole;

import java.time.LocalDateTime;

/**
 * Standard registered community contributor who submits disruption reports and confirmations.
 */
public class Contributor extends User {

    public Contributor() {
        setRole(UserRole.CONTRIBUTOR);
    }

    public Contributor(Long userId, String fullName, String email, String passwordHash,
                       String phone, LocalDateTime createdAt) {
        super(userId, fullName, email, passwordHash, phone, UserRole.CONTRIBUTOR, createdAt);
    }

    @Override
    public String getDashboardTitle() {
        return "My Community Contributions";
    }

    @Override
    public boolean canModerateReports() {
        return false;
    }
}
