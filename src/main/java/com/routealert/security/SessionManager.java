package com.routealert.security;

import com.routealert.model.User;
import com.vaadin.flow.server.VaadinSession;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Manages the authenticated {@link User} inside Vaadin's server-side HTTP session.
 */
@Component
public class SessionManager {

    private static final String SESSION_USER_KEY = "routealert.currentUser";

    public void setCurrentUser(User user) {
        VaadinSession session = VaadinSession.getCurrent();
        if (session != null) {
            session.setAttribute(SESSION_USER_KEY, user);
        }
    }

    public Optional<User> getCurrentUser() {
        VaadinSession session = VaadinSession.getCurrent();
        if (session == null) {
            return Optional.empty();
        }
        Object attr = session.getAttribute(SESSION_USER_KEY);
        if (attr instanceof User user) {
            return Optional.of(user);
        }
        return Optional.empty();
    }

    public boolean isLoggedIn() {
        return getCurrentUser().isPresent();
    }

    public boolean isAdmin() {
        return getCurrentUser().map(User::canModerateReports).orElse(false);
    }

    public void clearSession() {
        VaadinSession session = VaadinSession.getCurrent();
        if (session != null) {
            session.setAttribute(SESSION_USER_KEY, null);
            session.close();
        }
    }
}
