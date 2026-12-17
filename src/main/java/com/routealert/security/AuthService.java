package com.routealert.security;

import com.routealert.dao.UserDAO;
import com.routealert.enums.UserRole;
import com.routealert.exceptions.InvalidEventException;
import com.routealert.exceptions.UnauthorizedAccessException;
import com.routealert.model.Contributor;
import com.routealert.model.User;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Handles user registration, login authentication, and session logout.
 */
@Service
public class AuthService {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private final UserDAO userDAO;
    private final PasswordUtil passwordUtil;
    private final SessionManager sessionManager;

    public AuthService(UserDAO userDAO, PasswordUtil passwordUtil, SessionManager sessionManager) {
        this.userDAO = userDAO;
        this.passwordUtil = passwordUtil;
        this.sessionManager = sessionManager;
    }

    public User register(String fullName, String email, String password, String confirmPassword, String phone) {
        if (fullName == null || fullName.trim().length() < 2) {
            throw new InvalidEventException("Full name must be at least 2 characters.");
        }
        String normalizedEmail = email == null ? "" : email.trim().toLowerCase();
        if (!EMAIL_PATTERN.matcher(normalizedEmail).matches()) {
            throw new InvalidEventException("Please enter a valid email address.");
        }
        if (password == null || password.length() < 8) {
            throw new InvalidEventException("Password must be at least 8 characters long.");
        }
        if (!password.equals(confirmPassword)) {
            throw new InvalidEventException("Password and confirmation password do not match.");
        }
        if (userDAO.existsByEmail(normalizedEmail)) {
            throw new InvalidEventException("An account with this email address already exists.");
        }

        Contributor contributor = new Contributor();
        contributor.setFullName(fullName.trim());
        contributor.setEmail(normalizedEmail);
        contributor.setPasswordHash(passwordUtil.hash(password));
        contributor.setPhone(phone != null && !phone.isBlank() ? phone.trim() : null);
        contributor.setRole(UserRole.CONTRIBUTOR);

        return userDAO.save(contributor);
    }

    public User login(String email, String password) {
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            throw new UnauthorizedAccessException("Email and password are required.");
        }

        Optional<User> userOpt = userDAO.findByEmail(email.trim());
        if (userOpt.isEmpty()) {
            throw new UnauthorizedAccessException("Invalid email or password.");
        }

        User user = userOpt.get();
        if (!passwordUtil.matches(password, user.getPasswordHash())) {
            throw new UnauthorizedAccessException("Invalid email or password.");
        }

        sessionManager.setCurrentUser(user);
        return user;
    }

    public void logout() {
        sessionManager.clearSession();
    }
}
